# 一键打包 Debug + Release APK（Windows，无需 Android Studio）
# 依赖：JDK 17、Android SDK（platforms;android-34、build-tools;34.0.0）。
# 可通过环境变量 JAVA_HOME / ANDROID_HOME 指定；若存在 ..\toolchain\{jdk,sdk} 会优先使用本地 toolchain。
$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $MyInvocation.MyCommand.Path
$tool = $env:DEEPCHAT_TOOLCHAIN
if (-not $tool) { $tool = Join-Path (Split-Path -Parent $root) "toolchain" }

if (Test-Path (Join-Path $tool "jdk")) { $env:JAVA_HOME = Join-Path $tool "jdk" }
if (Test-Path (Join-Path $tool "sdk")) {
    $env:ANDROID_HOME = Join-Path $tool "sdk"
    $env:ANDROID_SDK_ROOT = $env:ANDROID_HOME
}
if (Test-Path (Join-Path $tool "gradle-home")) { $env:GRADLE_USER_HOME = Join-Path $tool "gradle-home" }
if (Test-Path (Join-Path $tool "tmp")) {
    $env:TEMP = Join-Path $tool "tmp"
    $env:TMP = Join-Path $tool "tmp"
}

$gradle = Join-Path $root "gradlew.bat"
if (-not (Test-Path $gradle)) { $gradle = Join-Path $tool "gradle-8.7\bin\gradle.bat" }
if (-not (Test-Path $gradle)) { throw "未找到 gradlew.bat，请先安装 Gradle 8.7 或使用 Android Studio 构建" }

Push-Location $root
try {
    $sdkDir = $env:ANDROID_HOME
    if ($sdkDir) {
        $escaped = $sdkDir -replace '\\', '/'
        Set-Content -Path (Join-Path $root "local.properties") -Value "sdk.dir=$escaped" -Encoding ASCII
    }
    & $gradle :app:assembleRelease :app:assembleDebug --no-daemon --console=plain
    if ($LASTEXITCODE -ne 0) { throw "gradle 退出码 $LASTEXITCODE" }

    $gradleFile = Get-Content (Join-Path $root "app\build.gradle.kts") -Raw
    $ver = if ($gradleFile -match 'versionName\s*=\s*"([^"]+)"') { $Matches[1] } else { "dev" }
    New-Item -ItemType Directory -Force -Path (Join-Path $root "dist") | Out-Null
    Copy-Item (Join-Path $root "app\build\outputs\apk\release\app-release.apk") (Join-Path $root "dist\DeepChat-$ver-release.apk") -Force
    Copy-Item (Join-Path $root "app\build\outputs\apk\debug\app-debug.apk") (Join-Path $root "dist\DeepChat-$ver-debug.apk") -Force
    "生成完毕：$(Join-Path $root 'dist')"
    Get-ChildItem (Join-Path $root "dist")
} finally {
    Pop-Location
}
