#!/usr/bin/env bash
set -euo pipefail

adb_komutu=${ADB:-adb}
paket=com.erkanoz.gezer.preview
etkinlik="$paket/com.erkanoz.gezer.MainActivity"
senaryo=${1:-acilis}

case "$senaryo" in
    acilis|sekme-secici|yirmi-sekme|katlama) ;;
    *) printf 'Senaryolar: acilis, sekme-secici, yirmi-sekme, katlama\n' >&2; exit 2 ;;
esac

if [[ $("$adb_komutu" get-state 2>/dev/null || true) != device ]]; then
    printf 'ADB üzerinden erişilebilen bir cihaz gerekli. Birden fazla cihaz varsa ANDROID_SERIAL kullanın.\n' >&2
    exit 1
fi
if [[ $("$adb_komutu" shell pm path "$paket") != package:* ]]; then
    printf 'Bağlı cihaza Gezer Deneme APK’sı kurulmalı.\n' >&2
    exit 1
fi

printf 'Cihaz: %s\n' "$("$adb_komutu" shell getprop ro.product.model | tr -d '\r')"
if [[ "$senaryo" == acilis ]]; then
    for kosu in 1 2 3; do
        printf 'Soğuk açılış %s\n' "$kosu"
        "$adb_komutu" shell am start -S -W -n "$etkinlik"
    done
else
    case "$senaryo" in
        sekme-secici) islem='Sekme seçiciyi beş kez açıp kapatın.' ;;
        yirmi-sekme) islem='20 test sekmesi arasında on kez geçin, sonra sekme seçiciyi açın.' ;;
        katlama) islem='İki bölme açıkken cihazı kapatıp açın ve iki bölme arasında odak değiştirin.' ;;
    esac
    read -r -p "Senaryoyu hazırlayın ve Enter’a basın. "
    "$adb_komutu" shell dumpsys gfxinfo "$paket" reset >/dev/null
    read -r -p "$islem Bitince Enter’a basın. "
    "$adb_komutu" shell dumpsys gfxinfo "$paket" | awk '/Total frames rendered|Janky frames|percentile/'
fi
"$adb_komutu" shell dumpsys meminfo "$paket" | awk '/TOTAL PSS:|TOTAL RSS:/'
