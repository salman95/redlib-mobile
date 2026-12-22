import subprocess, time, re, sys, os, xml.etree.ElementTree as ET
OUT = "out"; os.makedirs(OUT, exist_ok=True); PKG = "app.redlib.mobile"; fails = []; n = [0]
def adb(*a, **k): return subprocess.run(["adb", *a], capture_output=True, timeout=120, **k).stdout
def sh(c): return adb("shell", c).decode(errors="replace")
def shot(name):
    n[0] += 1; open(f"{OUT}/{n[0]:02d}_{name}.png", "wb").write(adb("exec-out", "screencap", "-p"))
def nodes():
    for _ in range(4):
        sh("rm -f /sdcard/u.xml; uiautomator dump /sdcard/u.xml"); x = sh("cat /sdcard/u.xml")
        if "<hierarchy" in x:
            res = []
            for e in ET.fromstring(x[x.index("<?xml"):] if "<?xml" in x else x).iter("node"):
                b = list(map(int, re.findall(r"\d+", e.get("bounds")))); res.append((e.get("text") or "", e.get("content-desc") or "", e.get("class"), b))
            return res
        time.sleep(1)
    return []
def find(t, exact=False):
    return [x for x in nodes() if any((s == t) if exact else (t in s) for s in x[:2])]
def tap(t, exact=False, idx=0):
    for _ in range(12):
        f = find(t, exact)
        if len(f) > idx:
            b = f[idx][3]; sh(f"input tap {(b[0]+b[2])//2} {(b[1]+b[3])//2}"); time.sleep(1.5); return True
        time.sleep(1)
    print("   can't tap", t); return False
def check(label, *texts, wait=25):
    end = time.time() + wait; miss = texts
    while time.time() < end:
        have = " \n ".join(a + " " + b for a, b, _, _ in nodes()); miss = [t for t in texts if t not in have]
        if not miss: break
        time.sleep(1)
    ok = not miss; print("PASS" if ok else "FAIL", label, "" if ok else f"missing {miss}", flush=True)
    if not ok:
        fails.append(label); print("   on screen:", [a or b for a, b, _, _ in nodes() if a or b][:40], flush=True)
    shot(re.sub(r"\W+", "_", label)); return ok
def launch(): sh(f"monkey -p {PKG} -c android.intent.category.LAUNCHER 1"); time.sleep(5)
for s in ("window_animation_scale", "transition_animation_scale", "animator_duration_scale"): sh(f"settings put global {s} 0")
print(adb("install", sys.argv[1]).decode()); adb("logcat", "-c"); launch()
check("v1.0.8 setup screen", "Connect to your Redlib")
ed = [x for x in nodes() if x[2].endswith("EditText")]
if ed: b = ed[0][3]; sh(f"input tap {(b[0]+b[2])//2} {(b[1]+b[3])//2}"); time.sleep(1); sh("input text http://10.0.2.2:8080"); time.sleep(1); sh("input keyevent 111")
tap("Connect", True); check("v1.0.8 feed", "Weekly Questions Thread")
tap("Save", True); tap("Communities", True); check("v1.0.8 saved one post", "1 saved")
sh(f"am force-stop {PKG}")
print("=== updating:", adb("install", "-r", sys.argv[2]).decode()); launch()
check("update keeps the instance and loads the feed", "Weekly Questions Thread")
tap("Communities", True); check("update keeps saved posts", "1 saved")
tap("Saved posts", True); check("saved posts screen", "Weekly Questions Thread", "saved ")
tap("Weekly Questions Thread"); check("post with comments", "Which phone should I buy?", "Top level reply", "Nested reply")
sh("input swipe 500 1600 500 500 300"); time.sleep(1); shot("post_scrolled")
sh("input keyevent 4"); time.sleep(1); sh("input keyevent 4"); time.sleep(1)
tap("Settings", True); check("settings", "Redlib instance", "http://10.0.2.2:8080"); tap("Test connection", True); check("test connection", "Connected", "0.36.0")
tap("Search", True); check("search tab", "Posts")
ed = [x for x in nodes() if x[2].endswith("EditText")]
if ed: b = ed[0][3]; sh(f"input tap {(b[0]+b[2])//2} {(b[1]+b[3])//2}"); time.sleep(1); sh("input text rust"); sh("input keyevent 66")
check("search results", "r/rust")
sh("input keyevent 111")
def link(u): sh(f"am start -a android.intent.action.VIEW -d '{u}' -n {PKG}/.MainActivity"); time.sleep(4)
link("https://www.reddit.com/user/spez"); check("reddit user link", "spez")
link("https://www.reddit.com/r/Android/s/AbCdEf"); check("share link through redirect", "Top level reply")
link("https://www.reddit.com/r/doesnotexist"); check("error page", "exist")
link("https://www.reddit.com/r/Android"); check("subreddit link", "Android News")
for i in range(5):
    sh("input swipe 500 1500 500 900 400"); time.sleep(3); shot(f"feed_scroll_{i}")
link("https://i.redd.it/abc123.png"); time.sleep(2); shot("image_viewer")
crash = [l for l in adb("logcat", "-d").decode(errors="replace").splitlines() if re.search(r"FATAL EXCEPTION|AndroidRuntime.*(Exception|Error)|" + PKG + ".*crash", l)]
log = adb("logcat", "-d", "-s", "AndroidRuntime:E").decode(errors="replace"); open(f"{OUT}/crash.txt", "w").write(log)
print("CRASHES" if crash else "no crashes", *crash[:20], sep="\n"); print("still running:", bool(sh(f"pidof {PKG}").strip()))
print("RESULT", "FAILED " + str(fails) if fails or crash else "ALL PASSED")
