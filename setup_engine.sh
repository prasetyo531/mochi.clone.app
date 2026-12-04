#!/usr/bin/env bash
# Pasang aplikasi Kembar ke dalam repo engine NewBlackbox.
#
# Pemakaian:
#   ./setup_engine.sh                 # clone NewBlackbox ke ../NewBlackbox
#   ./setup_engine.sh /path/ke/repo   # pakai folder NewBlackbox yang sudah ada
#
# Yang dilakukan:
#   1. Clone https://github.com/ALEX5402/NewBlackbox (kalau belum ada)
#   2. Simpan modul demo bawaan sebagai app_demo_backup/
#   3. Salin modul app/ Kembar ke repo itu
#   4. Sesuaikan nama modul engine di app/build.gradle
set -euo pipefail

HERE="$(cd "$(dirname "$0")" && pwd)"
TARGET="${1:-$HERE/../NewBlackbox}"

# Pin engine ke commit tertentu (disarankan): NEWBLACKBOX_REF=<sha> ./setup_engine.sh
REF="${NEWBLACKBOX_REF:-}"

if [ ! -d "$TARGET" ]; then
  echo "==> Clone NewBlackbox ke $TARGET"
  git clone https://github.com/ALEX5402/NewBlackbox.git "$TARGET"
fi
TARGET="$(cd "$TARGET" && pwd)"
cd "$TARGET"

if [ -n "$REF" ]; then
  echo "==> Checkout engine ke $REF"
  git -c advice.detachedHead=false checkout "$REF"
else
  echo "!! NEWBLACKBOX_REF kosong: memakai commit terbaru engine yang BELUM kamu review." >&2
fi
echo "    Commit engine: $(git rev-parse HEAD)"

echo "==> Patch privasi engine"
# 1) Engine merekam logcat terus-menerus ke folder publik Download/logs setiap aplikasi dibuka.
# 2) Default engine mengirim logcat + info perangkat ke server pihak ketiga saat crash.
CORE_JAVA="$(grep -rl --include='BlackBoxCore.java' 'class BlackBoxCore' . | grep -v '/build/' | head -n 1 || true)"
CFG_JAVA="$(grep -rl --include='ClientConfiguration.java' 'getLogSenderChatId' . | grep -v '/build/' | head -n 1 || true)"
if [ -n "$CORE_JAVA" ]; then
  perl -pi -e 's{^(\s*)startLogcat\(\);}{$1// startLogcat(); // dimatikan oleh Kembar (privasi)}' "$CORE_JAVA"
  if grep -Eq '^\s*startLogcat\(\);' "$CORE_JAVA"; then
    echo "!! Gagal mematikan startLogcat()" >&2; exit 1
  fi
  echo "    startLogcat() dimatikan"
fi
if [ -n "$CFG_JAVA" ]; then
  perl -0pi -e 's{(getLogSenderChatId\(\)\s*\{\s*return\s*)"[^"]*";}{${1}null;}' "$CFG_JAVA"
  if perl -0ne 'exit((/getLogSenderChatId\(\)\s*\{\s*return\s*null;/) ? 0 : 1)' "$CFG_JAVA"; then
    echo "    Kirim log ke server pihak ketiga dimatikan"
  else
    echo "!! Gagal mematikan kirim log" >&2; exit 1
  fi
fi

echo "==> Mencari modul engine (kelas BlackBoxCore)"
CORE_FILE="$(grep -rl --include='*.java' --include='*.kt' 'class BlackBoxCore' . | grep -v '/build/' | head -n 1 || true)"
if [ -z "$CORE_FILE" ]; then
  echo "!! Kelas BlackBoxCore tidak ditemukan di $TARGET. Apakah ini repo NewBlackbox?" >&2
  exit 1
fi
CORE_MODULE="$(echo "${CORE_FILE#./}" | cut -d/ -f1)"
echo "    Modul engine: :$CORE_MODULE"

if [ -d app ] && [ ! -f app/.kembar ]; then
  echo "==> Menyimpan modul demo bawaan ke app_demo_backup/"
  rm -rf app_demo_backup
  mv app app_demo_backup
fi

echo "==> Menyalin modul app Kembar"
rm -rf app
cp -R "$HERE/app" app
touch app/.kembar
perl -pi -e "s/project\\(':Bcore'\\)/project(':$CORE_MODULE')/" app/build.gradle

if ! grep -Eq "['\"]:app['\"]" settings.gradle* 2>/dev/null; then
  echo "!! settings.gradle tidak meng-include ':app'. Tambahkan baris: include ':app'" >&2
fi

echo
echo "Selesai. Buka folder ini di Android Studio:"
echo "    $TARGET"
echo "lalu jalankan konfigurasi 'app', atau build lewat terminal:"
echo "    ./gradlew :app:assembleDebug"
