#!/bin/bash
# 通用真机截图轮次脚本：bash shot_round.sh <轮次号> [--rebuild]
R="$1"; B="F:/D/40-LocalDouyin-Native"; ADB="F:/D/10-工具/platform-tools/adb.exe"
D="$B/shots/round$R"; mkdir -p "$D"
if [ "$2" = "--rebuild" ]; then bash "$B/build_and_install.sh" 2>&1 | tail -2; fi
"$ADB" shell input keyevent KEYCODE_WAKEUP >/dev/null 2>&1
"$ADB" shell wm dismiss-keyguard >/dev/null 2>&1
"$ADB" shell am force-stop com.localdouyin.nativeapp
"$ADB" logcat -c
"$ADB" shell am start -n com.localdouyin.nativeapp/.MainActivity >/dev/null
sleep 6
cap(){ "$ADB" exec-out screencap -p > "$D/$1.png"; }
dump(){ MSYS_NO_PATHCONV=1 "$ADB" shell "rm -f /sdcard/ui_r.xml" >/dev/null 2>&1; MSYS_NO_PATHCONV=1 "$ADB" shell uiautomator dump /sdcard/ui_r.xml >/dev/null 2>&1; MSYS_NO_PATHCONV=1 "$ADB" exec-out cat /sdcard/ui_r.xml > "$D/ui.xml" 2>/dev/null; }
cap 01_home; dump
echo "ROUND $R done: $(ls "$D"/*.png | wc -l) shots"
"$ADB" logcat -d -t 300 2>/dev/null | grep -E "FATAL|AndroidRuntime" | tail -5
