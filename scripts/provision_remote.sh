#!/usr/bin/env bash
set -euo pipefail

JDK_VERSION=21
ANDROID_TOOLS_BUILD=17093898
ANDROID_TOOLS_SHA1=004febf4fc1c08a429c3a8bb9811ce5b48c69652
ANDROID_PACKAGES=(
    'platform-tools'
    'platforms;android-36'
    'build-tools;36.0.0'
)
APT_PACKAGES=(ca-certificates curl git unzip)
DNF_PACKAGES=(curl git tar unzip)

as_root() {
    if [[ "$(id -u)" -eq 0 ]]; then
        "$@" </dev/null
    else
        sudo -n "$@" </dev/null
    fi
}

apt_get() {
    as_root env DEBIAN_FRONTEND=noninteractive NEEDRESTART_MODE=a \
        apt-get -o DPkg::Lock::Timeout=300 -o Acquire::Retries=3 "$@"
}

prepare_machine() {
    local needed_gb="$1"
    local installed="$2"
    local free_gb
    if ! as_root true 2>/dev/null; then
        printf 'User %s needs passwordless sudo on this machine.\n' "$(id -un)" >&2
        exit 1
    fi
    if command -v cloud-init >/dev/null; then
        echo 'Waiting for the machine to finish starting'
        as_root timeout 600 cloud-init status --wait >/dev/null 2>&1 || true
    fi
    free_gb="$(df -BG --output=avail "$HOME" | tail -n 1 | tr -dc 0-9)"
    if [[ ! -e "$installed" && "$free_gb" -lt "$needed_gb" ]]; then
        printf 'This needs %s GB of free disk, but only %s GB is free. Use a bigger disk.\n' "$needed_gb" "$free_gb" >&2
        exit 1
    fi
}

fetch() {
    curl -fsSL --retry 3 -o "$2" "$1"
}

find_jdk() {
    local home
    for home in "${JAVA_HOME:-}" "/usr/lib/jvm/java-$JDK_VERSION" /usr/lib/jvm/*; do
        if [[ -n "$home" && -x "$home/bin/javac" && "$("$home/bin/javac" -version 2>&1)" == "javac $JDK_VERSION"* ]]; then
            printf '%s\n' "$home"
            return
        fi
    done
}

install_temurin() {
    local work="$1"
    local codename
    codename="$(sed -n 's/^VERSION_CODENAME=//p' /etc/os-release)"
    fetch https://packages.adoptium.net/artifactory/api/gpg/key/public "$work/adoptium.asc"
    as_root install -m 644 -D "$work/adoptium.asc" /etc/apt/keyrings/adoptium.asc
    printf 'deb [signed-by=/etc/apt/keyrings/adoptium.asc] https://packages.adoptium.net/artifactory/deb %s main\n' "$codename" >"$work/adoptium.list"
    as_root install -m 644 "$work/adoptium.list" /etc/apt/sources.list.d/adoptium.list
    apt_get update -qq
    apt_get install -y -qq "temurin-$JDK_VERSION-jdk" >/dev/null
}

install_system_packages() {
    local work="$1"
    local missing=()
    local package
    if command -v apt-get >/dev/null; then
        for package in "${APT_PACKAGES[@]}"; do
            dpkg -s "$package" >/dev/null 2>&1 || missing+=("$package")
        done
        if [[ "${#missing[@]}" -gt 0 || -z "$(find_jdk)" ]]; then
            apt_get update -qq
        fi
        if [[ "${#missing[@]}" -gt 0 ]]; then
            printf 'Installing %s\n' "${missing[*]}"
            apt_get install -y -qq "${missing[@]}" >/dev/null
        fi
        if [[ -z "$(find_jdk)" ]]; then
            printf 'Installing JDK %s\n' "$JDK_VERSION"
            if apt-cache show "openjdk-$JDK_VERSION-jdk-headless" >/dev/null 2>&1; then
                apt_get install -y -qq "openjdk-$JDK_VERSION-jdk-headless" >/dev/null
            else
                install_temurin "$work"
            fi
        fi
    elif command -v dnf >/dev/null; then
        for package in "${DNF_PACKAGES[@]}"; do
            rpm -q --whatprovides "$package" >/dev/null 2>&1 || missing+=("$package")
        done
        if [[ -z "$(find_jdk)" ]]; then
            if grep -q '^ID="\?amzn' /etc/os-release; then
                missing+=("java-$JDK_VERSION-amazon-corretto-devel")
            else
                missing+=("java-$JDK_VERSION-openjdk-devel")
            fi
        fi
        if [[ "${#missing[@]}" -gt 0 ]]; then
            printf 'Installing %s\n' "${missing[*]}"
            as_root dnf install -y -q "${missing[@]}" >/dev/null
        fi
    else
        printf 'Only machines with apt or dnf are supported.\n' >&2
        exit 1
    fi
    if [[ -z "$(find_jdk)" ]]; then
        printf 'JDK %s was not found after installation.\n' "$JDK_VERSION" >&2
        exit 1
    fi
    if [[ ! -e "/usr/lib/jvm/java-$JDK_VERSION" ]]; then
        as_root mkdir -p /usr/lib/jvm
        as_root ln -s "$(find_jdk)" "/usr/lib/jvm/java-$JDK_VERSION"
    fi
}

ensure_swap() {
    local memory_kb
    memory_kb="$(sed -nE 's/^MemTotal: +([0-9]+).*/\1/p' /proc/meminfo)"
    if [[ "$memory_kb" -ge 12000000 || "$(wc -l </proc/swaps)" -gt 1 || -e /swapfile ]]; then
        return
    fi
    echo 'Adding 4 GB of swap'
    as_root dd if=/dev/zero of=/swapfile bs=1M count=4096 status=none
    as_root chmod 600 /swapfile
    as_root mkswap /swapfile >/dev/null
    if ! as_root swapon /swapfile; then
        as_root rm -f /swapfile
        echo 'This machine does not allow swap; large builds may run out of memory.' >&2
        return
    fi
    as_root sed -i '$a /swapfile none swap sw 0 0' /etc/fstab
}

install_android_sdk() {
    local work="$1"
    local sdk="$2"
    local sdkmanager="$sdk/cmdline-tools/latest/bin/sdkmanager"
    local missing=()
    local package
    for package in "${ANDROID_PACKAGES[@]}"; do
        [[ -d "$sdk/${package//;//}" ]] || missing+=("$package")
    done
    if [[ "${#missing[@]}" -eq 0 && -f "$sdk/licenses/android-sdk-license" ]]; then
        return
    fi
    if [[ ! -x "$sdkmanager" ]]; then
        echo 'Installing Android command-line tools'
        mkdir -p "$sdk/cmdline-tools"
        fetch "https://dl.google.com/android/repository/commandlinetools-linux-${ANDROID_TOOLS_BUILD}_latest.zip" "$work/tools.zip"
        echo "$ANDROID_TOOLS_SHA1  $work/tools.zip" | sha1sum -c --quiet -
        unzip -q "$work/tools.zip" -d "$work"
        mv -T "$work/cmdline-tools" "$sdk/cmdline-tools/latest"
    fi
    printf 'Accepting Android SDK licences and installing %s\n' "${missing[*]}"
    { yes 2>/dev/null || true; } | "$sdkmanager" --sdk_root="$sdk" --licenses >/dev/null
    if [[ "${#missing[@]}" -gt 0 ]]; then
        "$sdkmanager" --sdk_root="$sdk" "${missing[@]}" </dev/null >/dev/null
    fi
}

report() {
    local project_root="$1"
    local sdk="$2"
    printf 'JDK: %s\nAndroid SDK: %s\n' "$(find_jdk)" "$sdk"
    if [[ ! -f "$project_root/release.properties" ]]; then
        printf 'Needed for signed release APKs: %s and its keystore\n' "$project_root/release.properties"
    fi
    echo 'Provisioning finished.'
}

main() {
    local project_root="${1:?project path is required}"
    local sdk="${ANDROID_HOME:-$HOME/Android/Sdk}"
    if [[ "$(uname -m)" != x86_64 ]]; then
        printf 'Android build tools need an x86_64 machine, this one is %s.\n' "$(uname -m)" >&2
        exit 1
    fi
    work="$(mktemp -d "$HOME/.provision.XXXXXX")"
    trap 'rm -rf "$work"' EXIT
    prepare_machine 10 "$sdk/platforms/android-36"
    install_system_packages "$work"
    ensure_swap
    JAVA_HOME="$(find_jdk)"
    export JAVA_HOME
    export PATH="$JAVA_HOME/bin:$PATH"
    install_android_sdk "$work" "$sdk"
    report "$project_root" "$sdk"
}

main "$@"
