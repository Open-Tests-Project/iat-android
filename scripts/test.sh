#!/bin/sh
# Checks the shared files, then runs the tests of the core.
set -e
cd "$(dirname "$0")/.."
# The files taken from the shared repository are the ones shared.json records.
python3 scripts/shared_files.py check
# Gradle needs a Java. When none is set up, use the one inside Android Studio.
if [ -z "$JAVA_HOME" ] && ! /usr/libexec/java_home >/dev/null 2>&1; then
    studio="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
    if [ -d "$studio" ]; then
        export JAVA_HOME="$studio"
    fi
fi
./gradlew test "$@"
