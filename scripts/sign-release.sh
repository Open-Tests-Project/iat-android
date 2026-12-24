#!/bin/sh
# Builds the app for release and signs it with a key you name.
#
#     scripts/sign-release.sh /path/to/keystore [alias]
#
# Run it in your own terminal: the signing tool asks for the password of
# the keystore there, and nothing writes it down. The key and its password
# are never in this repository.
set -e
cd "$(dirname "$0")/.."
keystore="$1"
alias="${2:-zsimo}"
if [ -z "$keystore" ] || [ ! -f "$keystore" ]; then
    echo "Give the path of the keystore: scripts/sign-release.sh /path/to/keystore [alias]" >&2
    exit 2
fi
[ $# -ge 2 ] && shift 2 || shift 1
if [ -z "$JAVA_HOME" ] && ! /usr/libexec/java_home >/dev/null 2>&1; then
    studio="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
    [ -d "$studio" ] && export JAVA_HOME="$studio"
fi
if [ -z "$ANDROID_HOME" ] && [ -d "$HOME/Library/Android/sdk" ]; then
    export ANDROID_HOME="$HOME/Library/Android/sdk"
fi
# The newest build tools installed: zipalign and apksigner.
tools="$(ls -d "$ANDROID_HOME"/build-tools/* | sort -V | tail -1)"

./gradlew :app:assembleRelease --console=plain -q
out=app/build/outputs/apk/release
version="$(sed -n 's/.*versionName = "\(.*\)".*/\1/p' app/build.gradle.kts)"
code="$(sed -n 's/.*versionCode = \([0-9]*\).*/\1/p' app/build.gradle.kts)"
signed="$out/iat-$version-$code.apk"
"$tools/zipalign" -f -p 4 "$out/app-release-unsigned.apk" "$out/aligned.apk"
# Any more words given to this script go to the signing tool.
# Its warnings about Java can be ignored; a wrong password is said here too.
"$tools/apksigner" sign --ks "$keystore" --ks-key-alias "$alias" --out "$signed" "$@" "$out/aligned.apk"
rm -f "$out/aligned.apk"
echo
echo "Signed: $signed"
echo "Its certificate, to compare with the one Google Play has for the app:"
"$tools/apksigner" verify --print-certs "$signed" 2>/dev/null | grep -E "certificate DN|SHA-256|SHA-1|key size"
