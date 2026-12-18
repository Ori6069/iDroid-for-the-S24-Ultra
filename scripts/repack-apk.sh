#!/bin/sh
# SPDX-License-Identifier: GPL-3.0-or-later

# Builds the APK on a machine without a Mac, Go or Rust: the Java app, its resources, its native
# library (app/jni) and ikernel (scripts/build.sh) from this tree; the parts those make (the GPU's
# host, fwprep, iOS's side) from an official iDroid APK of the same commit. For changes to app/ and kernel/ only: it carries the
# official build's copy of everything else.
#   scripts/repack-apk.sh OFFICIAL.apk     -> build/apk/idroid.apk
# APP_ID (with APP_LABEL) makes it an app of its own, installed beside the official one, with its
# own copy of iOS (scripts/copy-ios.sh). Otherwise it is dev.ultrafruit.panel.
# ANDROID_NDK (default: the SDK's ndk/29.0.14206865) compiles the native library.
# The official APK's iOS helper (assets/share, Install.app) is iDroid's, named and drawn as iDroid,
# and cannot be rebuilt here: it is left out, all but its Android-folder extension, which has no
# name or picture of its own. KEEP_IDROID_HELPER=1 keeps it, for a build only for yourself: a
# build with it is not one to pass on (TRADEMARKS.md).
# VERSION_NAME and VERSION_CODE as for build-apk.sh. Signed with build/debug.keystore: keep it,
# as only builds with the same key install over one another and keep iOS.
set -e
[ -f "$1" ] || { echo "usage: $0 OFFICIAL.apk" >&2; exit 2; }
BASE="$(cd "$(dirname "$1")" && pwd)/$(basename "$1")"
cd "$(dirname "$0")/.."
SDK="${ANDROID_HOME:?the Android SDK}"
BT="$SDK/build-tools/$(ls "$SDK/build-tools" | sort -V | tail -1)"
JAR="$SDK/platforms/android-37.0/android.jar"
O=build/apk
tool() { for c in "$1" "$1.bat" "$1.exe"; do [ -f "$c" ] && { printf '%s\n' "$c"; return; }; done; echo "no $1" >&2; return 1; }
D8="$(tool "$BT/d8")"; APKSIGNER="$(tool "$BT/apksigner")"
PY=python3; "$PY" -c '' 2>/dev/null || PY=python  # Windows has a python3 that only opens its store
rm -rf "$O" && mkdir -p "$O/classes" "$O/dex" "$O/gen"
SRC=app
if [ -n "$APP_ID" ]; then
  # Names Android keeps one of for all apps: the package, the providers, the GPU's socket. The
  # Java classes keep theirs.
  SRC="$O/app"
  mkdir -p "$SRC" && cp -R app/src app/res app/AndroidManifest.xml "$SRC/"
  sed -i -e "s/android:authorities=\"dev\.ultrafruit\.panel\./android:authorities=\"$APP_ID./" \
    -e "s/android:taskAffinity=\"dev\.ultrafruit\.panel\./android:taskAffinity=\"$APP_ID./" \
    -e "s/android:label=\"Ultra Fruit\"/android:label=\"${APP_LABEL:-Ultra Fruit ($APP_ID)}\"/" "$SRC/AndroidManifest.xml"
  sed -i "s/android:targetPackage=\"dev\.ultrafruit\.panel\"/android:targetPackage=\"$APP_ID\"/" "$SRC/res/xml/shortcuts.xml"
  for f in Gpu IosFiles LogProvider MacDesktop; do
    sed -i -E "s/(SOCKET|AUTHORITY|PACKAGE_ID) = \"(@?)dev\.ultrafruit\.panel/\1 = \"\2$APP_ID/" "$SRC/src/dev/ultrafruit/panel/$f.java"
  done
fi
"$BT/aapt2" compile --dir "$SRC/res" -o "$O/res.zip"
"$BT/aapt2" link --debug-mode -o "$O/base.apk" -I "$JAR" --manifest "$SRC/AndroidManifest.xml" ${APP_ID:+--rename-manifest-package "$APP_ID"} --java "$O/gen" \
  --version-code "${VERSION_CODE:?}" --version-name "${VERSION_NAME:?}" "$O/res.zip"
javac --release 8 -encoding UTF-8 -Xlint:-options -cp "$JAR" -d "$O/classes" $(find "$SRC/src" "$O/gen" -name '*.java')
find "$O/classes" -name '*.class' > "$O/dex-args.txt"
"$D8" --lib "$JAR" --min-api 26 --output "$O/dex" "@$O/dex-args.txt"
# The app's native library names the Java package in its functions: built here, not taken.
NDK="${ANDROID_NDK:-$SDK/ndk/29.0.14206865}"
CC="$(tool "$NDK/toolchains/llvm/prebuilt/$(ls "$NDK/toolchains/llvm/prebuilt" | head -1)/bin/aarch64-linux-android29-clang")"
"$CC" -O2 -Wall -Wextra -shared -fPIC -o "$O/libidroidpanel.so" app/jni/display.c -landroid -lnativewindow -llog -ldl
"$PY" -I - "$BASE" "$O/base.apk" "$O/dex" build/android/ikernel "$O/libidroidpanel.so" <<'P'
import os, sys, zipfile
official, out, dex, ikernel, panel = sys.argv[1:]
mine = {'lib/arm64-v8a/libikernel.so': ikernel, 'lib/arm64-v8a/libidroidpanel.so': panel}
keep_helper = os.environ.get('KEEP_IDROID_HELPER') == '1'
def wanted(name):
    if name in mine or not name.startswith(('lib/', 'assets/')): return False
    return (keep_helper or not name.startswith('assets/share/')
            or name.startswith('assets/share/Payload/Install.app/PlugIns/Folder.appex/'))
with zipfile.ZipFile(official) as a, zipfile.ZipFile(out, 'a', zipfile.ZIP_DEFLATED) as b:
    for name in sorted(os.listdir(dex)):
        if name.endswith('.dex'): b.write(os.path.join(dex, name), name)
    for name, path in mine.items(): b.write(path, name)
    for e in a.infolist():
        if wanted(e.filename):
            b.writestr(e, a.read(e), e.compress_type)
P
"$BT/zipalign" -f 4 "$O/base.apk" "$O/aligned.apk"
KS=build/debug.keystore
[ -f "$KS" ] || keytool -genkeypair -keystore "$KS" -storepass android -keypass android -alias debug -keyalg RSA \
  -keysize 2048 -validity 10000 -dname "CN=iDroid debug" >/dev/null 2>&1
"$APKSIGNER" sign --ks "$KS" --ks-pass pass:android --key-pass pass:android --out "$O/idroid.apk" "$O/aligned.apk"
"$APKSIGNER" verify "$O/idroid.apk"
ls -l "$O/idroid.apk"
