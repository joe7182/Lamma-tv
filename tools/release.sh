#!/usr/bin/env bash
# Builds the two release APKs (the launcher and the games app) into dist/.
#
#   . ./local-env.sh && tools/release.sh
#
# Signing. An update only installs over an app signed with the same key, so releases that other people install
# must all be signed with one key that is kept safe. If ~/.lamma-tv/keystore.properties exists, both APKs are
# signed with the key it names; otherwise they are signed with this computer's debug key, which is fine for
# your own TV and wrong for a public release. The file has four lines:
#
#   storeFile=C:/Users/you/.lamma-tv/lamma-release.jks
#   storePassword=...
#   keyAlias=lamma
#   keyPassword=...
#
# Make the key once, yourself (you choose the password; nobody else should ever see it or the file):
#
# On Windows, tools/make-release-key.ps1 does all of this for you. By hand:
#
#   keytool -genkeypair -v -keystore ~/.lamma-tv/lamma-release.jks -alias lamma -keyalg RSA -keysize 4096 \
#     -validity 10000 -dname "CN=Lamma TV"
#
# Keep a copy of the .jks file and the password somewhere safe outside this computer. If it is lost, nobody
# who installed Lamma can update without removing it first. Neither file belongs in Git.
set -euo pipefail
cd "$(dirname "$0")/.."
: "${GRADLE:?source local-env.sh first}"
PROPS="$HOME/.lamma-tv/keystore.properties"
SIGN=()
if [ -f "$PROPS" ]; then
  get() { grep -E "^$1=" "$PROPS" | head -1 | cut -d= -f2- | tr -d '\r'; }
  SIGN=("-Pandroid.injected.signing.store.file=$(get storeFile)"
        "-Pandroid.injected.signing.store.password=$(get storePassword)"
        "-Pandroid.injected.signing.key.alias=$(get keyAlias)"
        "-Pandroid.injected.signing.key.password=$(get keyPassword)")
  echo "Signing with the release key named in $PROPS"
else
  echo "No $PROPS: signing with this computer's debug key (for your own TV only)."
fi
mkdir -p dist
(cd launcher && "$GRADLE" --offline -q assembleRelease testDebugUnitTest "${SIGN[@]}")
(cd games && "$GRADLE" --offline -q assembleRelease testDebugUnitTest "${SIGN[@]}")
cp launcher/app/build/outputs/apk/release/app-release.apk dist/lamma-home.apk
cp games/app/build/outputs/apk/release/app-release.apk dist/lamma-games.apk
ls -la dist/lamma-home.apk dist/lamma-games.apk | awk '{print $5, $9}'
