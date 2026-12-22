"""Fake Redlib: serves the test fixture pages, sample images and a short video, and logs requests."""
import http.server, re, os, sys, struct, zlib
D = os.path.dirname(os.path.abspath(__file__))
page = lambda n: open(f"{D}/pages/{n}.html", encoding="utf-8").read()
def png(w, h, rgb):
    row = b"\0" + bytes(rgb) * w
    ch = lambda t, d: struct.pack(">I", len(d)) + t + d + struct.pack(">I", zlib.crc32(t + d))
    return b"\x89PNG\r\n\x1a\n" + ch(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 2, 0, 0, 0)) + ch(b"IDAT", zlib.compress(row * h)) + ch(b"IEND", b"")
COL = [(70, 130, 180), (200, 80, 80), (80, 160, 90), (220, 170, 60), (140, 90, 180)]
class H(http.server.BaseHTTPRequestHandler):
    protocol_version = "HTTP/1.1"
    def out(self, code, body, ctype, extra=()):
        self.send_response(code); self.send_header("Content-Type", ctype); self.send_header("Content-Length", str(len(body)))
        for k, v in extra: self.send_header(k, v)
        self.end_headers(); self.wfile.write(body)
    def log_message(self, *a): pass
    def do_POST(self): self.do_GET()
    def do_GET(self):
        p, _, q = self.path.partition("?")
        ck = self.headers.get("Cookie") or ""
        print(self.command, self.path, "| UA", self.headers.get("User-Agent"), "| cookies", "layout=card" in ck and "use_hls=on" in ck, "| filters", re.findall(r"filters=([^;]*)", ck), flush=True)
        html = lambda t, c=200, e=(): self.out(c, t.encode(), "text/html; charset=utf-8", e)
        if p == "/info.json": return self.out(200, b'{"package_name":"redlib","crate_version":"0.36.0","git_commit":"smoke"}', "application/json")
        if p.startswith(("/hls/", "/vid/")):
            f = f"{D}/media/{os.path.basename(p)}"; data = open(f, "rb").read()
            t = {"m3u8": "application/vnd.apple.mpegurl", "ts": "video/mp2t", "mp4": "video/mp4"}[f.rsplit(".", 1)[1]]
            r = re.match(r"bytes=(\d+)-(\d*)", self.headers.get("Range") or "")
            if r:
                a = int(r[1]); b = int(r[2] or len(data) - 1); b = min(b, len(data) - 1)
                return self.out(206, data[a:b + 1], t, [("Content-Range", f"bytes {a}-{b}/{len(data)}"), ("Accept-Ranges", "bytes")])
            return self.out(200, data, t, [("Accept-Ranges", "bytes")])
        if re.search(r"\.(png|jpg|gif)$", p): return self.out(200, png(640, 420, COL[sum(p.encode()) % 5]), "image/png")
        if "/s/" in p: return html("", 303, [("Location", "/r/Android/comments/1abcde/weekly_questions_thread/")])
        if "gal01" in p: return html(page("post_gallery"))
        if "/comments/" in p: return html(page("post"))
        if p.endswith("/search"): return html(page("search"))
        if p.startswith("/user/"): return html(page("user"))
        if p.startswith("/r/doesnotexist"): return html(page("error"), 404)
        if p.startswith("/r/"):
            t = page("subreddit").replace('<small class="nsfw">NSFW</small> <small class="spoiler">Spoiler</small>', "")
            return html(t.replace('accesskey="N"', "") if "after=" in q else t)
        self.out(404, b"nope", "text/plain")
http.server.ThreadingHTTPServer(("0.0.0.0", 8080), H).serve_forever()
