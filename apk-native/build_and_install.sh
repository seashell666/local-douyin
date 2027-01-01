#!/bin/bash
# 构建并安装到真机（32ae2fcf）。用法：bash build_and_install.sh [launch]
set -e
export JAVA_HOME="F:/D/30-LocalDouyin/jdk-17.0.20.1+1"
export PATH="$JAVA_HOME/bin:$PATH"
cd "F:/D/40-LocalDouyin-Native"
cmd.exe //c "F:\\D\\30-LocalDouyin\\gradle-dist\\gradle-8.7\\bin\\gradle.bat -p F:\\D\\40-LocalDouyin-Native assembleDebug --console=plain -q" 2>&1 | grep -E "^e:|error:|FAILED|BUILD" || true
APK="F:/D/40-LocalDouyin-Native/app/build/outputs/apk/debug/app-debug.apk"
ADB="F:/D/10-工具/platform-tools/adb.exe"
MSYS_NO_PATHCONV=1 "$ADB" push "$APK" /data/local/tmp/ldnative.apk >/dev/null
MSYS_NO_PATHCONV=1 "$ADB" shell "su -c 'pm install -r /data/local/tmp/ldnative.apk'"
if [ "$1" = "launch" ]; then
  "$ADB" shell am force-stop com.localdouyin.nativeapp
  "$ADB" shell am start -n com.localdouyin.nativeapp/.MainActivity >/dev/null
fi
