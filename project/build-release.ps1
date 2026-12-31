$ErrorActionPreference = 'Stop'
$base = Split-Path -Parent $PSScriptRoot
$env:JAVA_HOME = "$base\toolchain\jdk"
$env:ANDROID_HOME = "$base\toolchain\android-sdk"
$env:ANDROID_SDK_ROOT = "$base\toolchain\android-sdk"
$env:GRADLE_USER_HOME = "$base\toolchain\gradle-home"
$env:PATH = "$base\toolchain\jdk\bin;$base\toolchain\android-sdk\platform-tools;$base\toolchain\android-sdk\build-tools\35.0.1;$base\toolchain\android-cli;$env:PATH"

Push-Location "$base\project"
try {
    & .\gradlew.bat testDebugUnitTest assembleRelease
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
    $apk = "$base\project\app\build\outputs\apk\release\app-release.apk"
    $dest = "$base\output\DeepSeekStudyHelper-release.apk"
    New-Item -ItemType Directory -Path "$base\output" -Force | Out-Null
    Copy-Item -Path $apk -Destination $dest -Force
    & "$base\toolchain\android-sdk\build-tools\35.0.1\apksigner.bat" verify --verbose --print-certs $dest
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
} finally {
    Pop-Location
}
