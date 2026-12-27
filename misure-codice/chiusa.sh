A=it.navigatore.italia; mkdir -p misure
adb shell settings put global hide_error_dialogs 1; adb shell wm size 720x1600; adb shell wm density 280; adb shell settings put system screen_off_timeout 1800000
for v in vecchia uscita vecchia uscita; do
  adb uninstall $A >/dev/null 2>&1; adb install -r $v/Navigatore-Italia-emulatore.apk | tail -1
  for p in ACCESS_FINE_LOCATION ACCESS_COARSE_LOCATION POST_NOTIFICATIONS; do adb shell pm grant $A android.permission.$p; done
  adb logcat -c; adb shell am start -W -n $A/.MainActivity --ez prova true --es stile giorno --es fase chiusa >/dev/null; sleep 75
  echo "ESITO $v: $(adb logcat -d | grep 'chiusa \[' | tail -1 | cut -c60-240)"; adb logcat -d | grep -E "navigatore *: percorso|navigatore: percorso" | cut -c40-300 | sed "s/^/ESITO   /" | tail -4; adb shell am force-stop $A
done
exit 0
