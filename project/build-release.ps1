$ErrorActionPreference = 'Stop'
$base = 'D:\Apps\DeepSeekStudyHelper'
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
    Copy-Item -Path $apk -Destination $dest -Force
    & "$base\toolchain\android-sdk\build-tools\35.0.1\apksigner.bat" verify --verbose --print-certs $dest
} finally {
    Pop-Location
}
