#!/bin/sh
# Geniş engel listesini (HaGeZi Multi LIGHT) yeniler: app/src/main/assets/engel-genis.txt
set -e
cd "$(dirname "$0")/.."
gecici=$(mktemp)
curl -fsSL https://raw.githubusercontent.com/hagezi/dns-blocklists/main/wildcard/light-onlydomains.txt -o "$gecici"
{
  echo "# HaGeZi's Multi LIGHT (alan adı + alt alanları). Kaynak: https://github.com/hagezi/dns-blocklists"
  echo "# Lisans: GPL-3.0 (https://github.com/hagezi/dns-blocklists/blob/main/LICENSE). $(grep '^# Version' "$gecici" | sed 's/# //')"
  echo "# Güncellemek için: araclar/engel-guncelle.sh"
  grep -v '^#' "$gecici" | grep .
} > app/src/main/assets/engel-genis.txt
rm -f "$gecici"
echo "$(grep -vc '^#' app/src/main/assets/engel-genis.txt) alan adı yazıldı."
