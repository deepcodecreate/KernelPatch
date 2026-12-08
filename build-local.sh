#!/usr/bin/env bash
set -e
cd "$(dirname "$0")"
export CARGO_NET_GIT_FETCH_WITH_CLI=true
export ANDROID_HOME="${ANDROID_HOME:-$HOME/android-sdk}"
chmod +x build.py app/gradlew
python3 build.py ndk
python3 build.py -v app
ls -lh out/*.apk
