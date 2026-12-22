set -x; mkdir -p out; APP=$(find ../iosApp/build/Build/Products -maxdepth 2 -name 'Redlib.app' | head -1)
UDID=$(xcrun simctl list devices available -j | python3 -c "import json,sys; d=json.load(sys.stdin)['devices']; print([x['udid'] for k,v in sorted(d.items()) if 'iOS' in k for x in v if x['name'].startswith('iPhone')][-1])")
xcrun simctl boot $UDID; xcrun simctl bootstatus $UDID -b | tail -1; xcrun simctl install $UDID "$APP"
xcrun simctl spawn $UDID defaults write com.apple.launchservices.schemeapproval "com.apple.CoreSimulator.CoreSimulatorBridge-->redlib" app.redlib.mobile
xcrun simctl shutdown $UDID; xcrun simctl boot $UDID; xcrun simctl bootstatus $UDID -b | tail -1
A="app.redlib.mobile"; s() { sleep $2; xcrun simctl io $UDID screenshot out/$1.png; xcrun simctl spawn $UDID launchctl list | grep -c "$A" | sed "s/^/$1 running: /"; }
xcrun simctl launch $UDID $A; s 01_setup 12
xcrun simctl terminate $UDID $A; xcrun simctl launch $UDID $A -instance_url http://127.0.0.1:8080 -autoplay ALWAYS; s 02_home 15
i=3; for l in redlib://r/Android/comments/1abcde/x/ redlib://r/EarthPorn/comments/1gal01/x/ redlib://user/spez "redlib://open?url=https%3A%2F%2Fwww.reddit.com%2Fr%2FAndroid%2Fs%2FAbC" redlib://r/Android redlib://search?q=rust; do xcrun simctl openurl $UDID "$l"; s 0${i}_link 14; i=$((i+1)); done
xcrun simctl terminate $UDID $A; xcrun simctl launch $UDID $A -instance_url http://127.0.0.1:8080 -theme_mode DARK -layout COMPACT; s 09_dark_compact 10
find ~/Library/Logs/DiagnosticReports -name 'Redlib*' -newer ios.sh -exec head -c 6000 {} \; > out/crash.txt; wc -c out/crash.txt
