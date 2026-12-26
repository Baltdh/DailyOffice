#!/bin/bash
set -x
P=com.baltdh.dailyoffice.teste; D=/sdcard/Android/data/$P/files
adb install -r app/build/outputs/apk/debug/*.apk
adb install -r app/build/outputs/apk/androidTest/debug/*.apk
adb shell mkdir -p $D; adb push .github/preview/receipt.jpg $D/receipt.jpg; adb shell chmod -R 777 $D
adb shell settings put secure show_ime_with_hard_keyboard 1
for m in claro escuro; do
  [ $m = escuro ] && adb shell cmd uimode night yes
  adb logcat -c
  adb shell am instrument -w -e mode $m $P.test/androidx.test.runner.AndroidJUnitRunner | tee -a out/result.txt
  adb logcat -d AndroidRuntime:E '*:S' | tail -60 >> out/result.txt
done
adb pull $D out/shots
true
