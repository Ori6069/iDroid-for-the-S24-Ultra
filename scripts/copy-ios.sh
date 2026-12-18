#!/bin/sh
# SPDX-License-Identifier: GPL-3.0-or-later

# Copies an installed iOS, with its apps and data, from one iDroid app on the device to another
# (scripts/repack-apk.sh with APP_ID), on the device itself. The first is only read. Both have to
# be debuggable, and iOS shut down in both.
#   scripts/copy-ios.sh [FROM] TO        (FROM: dev.ultrafruit.panel)
#   RESUME=1 scripts/copy-ios.sh ...     after a copy whose files are there: sets attributes, checks
# Needs build/android/tree-manifest (tools/tree-manifest.c, static, for the device): tar keeps
# neither the extended attributes ikernel keeps iOS's file modes in, nor says whether the copy is whole.
set -e
cd "$(dirname "$0")/.."
export MSYS_NO_PATHCONV=1
ADB="${ADB:-adb}"
FROM=dev.ultrafruit.panel
[ $# -lt 2 ] || { FROM=$1; shift; }
TO="${1:?the app to copy to}"
TM=/data/local/tmp/tree-manifest
"$ADB" push build/android/tree-manifest $TM >/dev/null
"$ADB" shell "chmod 755 $TM; cat > /data/local/tmp/copy-ios.sh" <<'D'
set -e
FROM=$1 TO=$2 RESUME=$3 TM=/data/local/tmp/tree-manifest W=/data/local/tmp/copy-ios
for p in $FROM $TO; do
  run-as $p true || { echo "$p: not installed, or not debuggable" >&2; exit 1; }
  if run-as $p sh -c 'ps -o ARGS= -u $(id -u)' | grep -qE 'libikernel|launchd'; then echo "iOS runs in $p: shut it down first" >&2; exit 1; fi
done
if [ -z "$RESUME" ] && run-as $TO test -e files/root; then echo "$TO has an iOS already" >&2; exit 1; fi
mkdir -p $W
for p in $FROM $TO; do run-as $p sh -c "cat > cache/tree-manifest && chmod 700 cache/tree-manifest" < $TM; done
# The same names on both sides: without the running system's, and the checker's own.
list() { run-as $1 sh -c "for d in root disks firmware gpu mac camera-provider; do [ ! -e files/\$d ] || { echo \"@ \$d\"; cache/tree-manifest list files/\$d; }; done"; }
if [ -z "$RESUME" ]; then
need=$(run-as $FROM du -sk files | cut -f1)
free=$(df -k /data | tail -1 | awk '{print $4}')
[ $free -gt $((need + 4000000)) ] || { echo "not enough room: needs $need KB, has $free KB" >&2; exit 1; }
echo "reading the original"; list $FROM > $W/from
echo "copying $((need / 1048576)) GB"
# tar says it failed for the sockets a system left, which it cannot keep: the check below decides.
run-as $FROM tar -c --sparse --exclude=files/.ikernel-shm --exclude='files/*.lock' \
  --exclude='files/*.fifo' --exclude='files/*.log' -f - files 2>$W/tar-c.err |
  run-as $TO tar -x --restrict -f - 2>$W/tar-x.err || true
cat $W/tar-c.err $W/tar-x.err | grep -v "unknown file type '140000'" | head -5 || true
fi
run-as $TO mkdir -p -m 771 shared_prefs
for f in $(run-as $FROM ls shared_prefs); do
  case $f in android.app.*) continue ;; esac  # ids Android itself counts, for each app
  run-as $FROM cat shared_prefs/$f | run-as $TO sh -c "umask 007; cat > shared_prefs/$f"
done
echo "attributes and modes"
for d in root disks firmware gpu mac camera-provider; do
  run-as $FROM test -e files/$d || continue
  awk -v d=$d '$1 == "@" { on = $2 == d; next } on' $W/from | run-as $TO cache/tree-manifest apply files/$d
done
echo "checking the copy"; list $TO > $W/to
run-as $FROM rm cache/tree-manifest; run-as $TO rm cache/tree-manifest
wc -l $W/from $W/to
if cmp $W/from $W/to; then echo "the copy is the same as the original"; else diff $W/from $W/to | head -20; exit 1; fi
D
"$ADB" shell "sh /data/local/tmp/copy-ios.sh $FROM $TO $RESUME"
