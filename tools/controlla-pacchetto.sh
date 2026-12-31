#!/bin/bash
# Controlla il file per Google Play prima di firmarlo: nome, numero, permessi, processori e librerie pronte per le pagine di memoria da 16 KB (obbligatorie sul Play).
# uso: controlla-pacchetto.sh file.aab bundletool.jar
A=$1; B="java -jar $2"; no=0; bene() { echo "ok $1"; }; male() { echo "NO $1"; no=1; }
$B dump manifest --bundle="$A" > /tmp/manifesto.xml || exit 1; M=/tmp/manifesto.xml
grep -q 'package="it.navigatore.italia"' $M && bene "nome it.navigatore.italia" || male "nome"
echo "   versione $(grep -o 'android:versionCode="[0-9]*"' $M | head -1) $(grep -o 'android:versionName="[^"]*"' $M | head -1) $(grep -o 'android:targetSdkVersion="[0-9]*"' $M)"
grep -q 'android:debuggable="true"' $M && male "è una versione di prova" || bene "non è una versione di prova"
for p in REQUEST_INSTALL_PACKAGES UPDATE_PACKAGES_WITHOUT_USER_ACTION MANAGE_EXTERNAL_STORAGE ACCESS_BACKGROUND_LOCATION; do grep -q "permission.$p" $M && male "permesso $p" || bene "senza $p"; done
grep -q 'androidx.car.app.CarAppService' $M && grep -q 'androidx.car.app.category.NAVIGATION' $M && grep -q 'com.google.android.gms.car.application' $M && bene "Android Auto dichiarato" || male "Android Auto"
grep -q 'CarAppActivity\|hardware.type.automotive' $M && male "ci sono pezzi della variante di prova" || bene "senza pezzi di prova"
echo "   permessi: $(grep -o 'uses-permission[^>]*name="[^"]*"' $M | sed 's/.*name="//;s/"//;s/android.permission.//' | tr '\n' ' ')"
T=$(mktemp -d); unzip -q "$A" 'base/lib/*' -d "$T"; for d in "$T"/base/lib/*; do echo "   $(basename "$d"): $(ls "$d" | wc -l) librerie"; done
for f in "$T"/base/lib/arm64-v8a/*.so "$T"/base/lib/x86_64/*.so; do p=$(readelf -lW "$f" | awk '$1=="LOAD"{print $NF}' | sort -u | tr '\n' ' '); case "$p" in *0x1000\ *|*0x2000\ *) male "16 KB: ${f#$T/base/lib/} ($p)";; *) bene "16 KB: ${f#$T/base/lib/}";; esac; done
[ $no = 0 ] && echo "TUTTO BENE" || echo "CI SONO PROBLEMI"; exit $no
