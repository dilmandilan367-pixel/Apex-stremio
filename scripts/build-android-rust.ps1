$ErrorActionPreference = "Stop"

if (-not (Get-Command cargo -ErrorAction SilentlyContinue)) {
    throw "Rust is not installed. Install rustup from https://rustup.rs and reopen PowerShell."
}

if (-not (Get-Command cargo-ndk -ErrorAction SilentlyContinue)) {
    Write-Host "Installing cargo-ndk..."
    cargo install cargo-ndk --locked
}

$ndk = $env:ANDROID_NDK_HOME
if (-not $ndk -and $env:ANDROID_HOME) {
    $ndkRoot = Join-Path $env:ANDROID_HOME "ndk"
    if (Test-Path $ndkRoot) {
        $ndk = Get-ChildItem $ndkRoot -Directory | Sort-Object Name -Descending | Select-Object -First 1 -ExpandProperty FullName
    }
}
if (-not $ndk -and $env:ANDROID_SDK_ROOT) {
    $ndkRoot = Join-Path $env:ANDROID_SDK_ROOT "ndk"
    if (Test-Path $ndkRoot) {
        $ndk = Get-ChildItem $ndkRoot -Directory | Sort-Object Name -Descending | Select-Object -First 1 -ExpandProperty FullName
    }
}
if (-not $ndk) {
    throw "Android NDK not found. Install it in Android Studio SDK Manager and set ANDROID_NDK_HOME."
}
$env:ANDROID_NDK_HOME = $ndk
rustup target add aarch64-linux-android x86_64-linux-android
if ($LASTEXITCODE -ne 0) { throw "Could not install Rust Android targets." }

$repoRoot = Split-Path -Parent $PSScriptRoot
Push-Location $repoRoot
try {
    cargo ndk -t arm64-v8a -t x86_64 -o apps/android/app/src/main/jniLibs build --release -p apex-android-bridge
    if ($LASTEXITCODE -ne 0) { throw "Rust Android JNI build failed." }
    Write-Host "Rust JNI libraries are ready in apps/android/app/src/main/jniLibs."
}
finally {
    Pop-Location
}
