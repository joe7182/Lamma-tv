#!/usr/bin/env bash
# Screenshots of country backdrops from the emulator, for reviewing the drawings.
#   tools/scene-shots.sh OUT_DIR MINUTE COUNTRY [COUNTRY...]     e.g.  tools/scene-shots.sh shots/scenes 1140 IQ KW
set -e
. "$(dirname "$0")/../local-env.sh"
out="$1"; minute="$2"; shift 2
mkdir -p "$out"
for c in "$@"; do
  "$ADB" -s emulator-5554 shell am start -S -n com.gathin.tvhome/tv.lamma.scene.ScenePreviewActivity \
    --es country "$c" --ei minute "$minute" >/dev/null
  sleep 2.5
  "$ADB" -s emulator-5554 exec-out screencap -p > "$out/$c-$minute.png"
done
ls "$out" | wc -l
