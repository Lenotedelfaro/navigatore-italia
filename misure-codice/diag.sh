A=it.navigatore.italia
adb install -r uscita/Navigatore-Italia-emulatore.apk | tail -1
for p in ACCESS_FINE_LOCATION ACCESS_COARSE_LOCATION; do adb shell pm grant $A android.permission.$p; done
adb logcat -G 8M; adb logcat -c; adb logcat -b crash -c
adb shell am start -n $A/.MainActivity; sleep 30
echo "== finestra"; echo "pid $(adb shell pidof $A)"; adb shell getprop ro.hardware.vulkan
echo "== chiusura"; adb logcat -b crash -d | cut -c30-240 | head -45
echo "== prima"; adb logcat -d | grep -iE "navigatore|vigatore|filament|vulkan|mbgl" | grep -vE "PackageManager|Finsky|GC" | cut -c1-220 | head -40
exit 0
