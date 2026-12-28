#!/usr/bin/env bash
set -euo pipefail

export JAVA_HOME="${JAVA_HOME:-/usr/lib/jvm/java-21}"
export ANDROID_HOME="${ANDROID_HOME:-$HOME/Android/Sdk}"
export PATH="$JAVA_HOME/bin:$PATH"

target="${1:?target is required}"
run_id="${2:?run id is required}"
version="${3:?version is required}"
artifact_root="build/remote-artifacts/$run_id"
mkdir -p "$artifact_root"

copy_apks() {
    local variant="$1"
    mkdir -p "$artifact_root/$variant"
    for apk in app/build/outputs/apk/"$variant"/*.apk; do
        [[ -f "$apk" ]] || continue
        cp "$apk" "$artifact_root/$variant/$(basename "$apk" .apk)-v$version.apk"
    done
}

build_debug() {
    ./gradlew :app:assembleDebug
    copy_apks debug
}

build_release() {
    ./gradlew :app:assembleRelease
    copy_apks release
}

run_tests() {
    ./gradlew :app:testDebugUnitTest
}

case "$target" in
    debug)
        build_debug
        ;;
    release)
        build_release
        ;;
    test)
        run_tests
        ;;
    all)
        run_tests
        build_debug
        build_release
        ;;
    *)
        printf 'Unknown remote build target: %s\n' "$target" >&2
        exit 2
        ;;
esac
