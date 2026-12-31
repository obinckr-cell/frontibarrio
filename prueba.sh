P=com.frontibarrio.app; adb root; sleep 4; adb wait-for-device
adb install prueba.apk; adb shell pm grant $P android.permission.POST_NOTIFICATIONS
adb logcat -c; adb shell am start -n $P/.MainActivity; sleep 100
adb exec-out screencap -p > sal/1-inicio.png
adb logcat -d | grep -iE 'AndroidRuntime|FATAL|Firebase|frontibarrio|GmsClient|FA |SERVICE_NOT' | tail -150 > sal/log1.txt; adb shell ls -la /data/data/$P/shared_prefs >> sal/log1.txt
D=/data/data/$P/shared_prefs/frontibarrio.xml
echo "TOKEN: $(adb shell cat $D | grep -o 'name="token">.\{12\}')" | tee sal/r.txt
av(){ adb shell "am broadcast -a com.google.android.c2dm.intent.RECEIVE -n $P/com.google.firebase.iid.FirebaseInstanceIdReceiver --es google.message_id $1 --es t '$2' --es x '$3' --es ruta chat:T_C --es para $4 --es f $5"; sleep 6; }
ver(){ echo "$1: $(adb shell dumpsys notification --noredact | grep -A60 "pkg=$P" | grep -E 'android.(title|text)=' | tr -d '\r' | sort -u | tr '\n' ' ')" | tee -a sal/r.txt; }
# cuenta de prueba y app cerrada del todo
adb shell input keyevent HOME; sleep 2; adb shell am kill $P; sleep 3
U=$(adb shell stat -c %u /data/data/$P)
adb shell cat $D > prefs.xml; python3 - <<'Y'
s=open('prefs.xml').read()
s=s.replace('</map>','<string name="cfg">{&quot;uid&quot;:&quot;C&quot;}</string><boolean name="push" value="true"/></map>') if '</map>' in s else '<map><string name="cfg">{&quot;uid&quot;:&quot;C&quot;}</string></map>'
open('prefs.xml','w').write(s)
Y
adb push prefs.xml $D; adb shell chown $U:$U $D; adb shell restorecon $D
adb shell "pidof $P && kill -9 \$(pidof $P)"; sleep 2; echo "proceso antes: [$(adb shell pidof $P)]" | tee -a sal/r.txt
av m1 "Otra cuenta" "no debe salir" X 1; ver "aviso para otra cuenta"
av m2 "Vancho el del barrio" "La tienda confirmó el pedido" C 9999999999998; ver "app cerrada"
av m3 "Vancho el del barrio" "El pedido va en camino" C 9999999999999; ver "segundo aviso"
adb shell cmd statusbar expand-notifications; sleep 3; adb exec-out screencap -p > sal/2-aviso.png
adb shell cmd statusbar collapse; adb logcat -d | grep -E "AndroidRuntime|FATAL|FirebaseMessaging|FirebaseApp" | tail -120 > sal/log.txt; adb shell dumpsys activity services $P | grep -i foreground >> sal/log.txt; true
