# Instala el APK optimizado, lo abre, cambia de pestaña y falla si la app se cierra
set -e
adb install app/build/outputs/apk/release/app-release.apk
adb logcat -c
adb shell am start -W -n com.santicas.migym/.MainActivity
sleep 20
adb shell input swipe 900 1000 100 1000 200
sleep 2
adb shell input swipe 900 1000 100 1000 200
sleep 3
# Como al tocar el play de un widget
adb shell am start -W -n com.santicas.migym/.MainActivity -f 0x14000000 --ei tab 2
sleep 5
if adb logcat -d -b crash | grep -q com.santicas.migym; then adb logcat -d -b crash; exit 1; fi
adb shell pidof com.santicas.migym
