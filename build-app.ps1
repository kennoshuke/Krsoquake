# 卡诺数科预警 · 电视版 —— 手工构建脚本（无需 Gradle）
# 依赖：JDK（JAVA_HOME）与 Android SDK（ANDROID_HOME），build-tools 需含 aapt.exe / lib\dx.jar / zipalign.exe / lib\apksigner.jar
# 用法：powershell -ExecutionPolicy Bypass -File .\build-app.ps1
# 可选环境变量：BUILD_TOOLS（指定 build-tools 目录）、ANDROID_JAR（指定 android.jar 路径）
$ErrorActionPreference = 'Stop'

$root    = $PSScriptRoot
$srcMain = Join-Path $root 'app\src\main'
$out     = Join-Path $root 'build'

# ---- 1) 定位 Android 构建工具 ----
$sdk = $env:ANDROID_HOME
if (-not $sdk) { $sdk = $env:ANDROID_SDK_ROOT }

$bt = $env:BUILD_TOOLS
if (-not $bt -and $sdk) {
    $cands = Get-ChildItem (Join-Path $sdk 'build-tools') -Directory -ErrorAction SilentlyContinue |
        Where-Object { (Test-Path (Join-Path $_.FullName 'aapt.exe')) -and (Test-Path (Join-Path $_.FullName 'lib\dx.jar')) } |
        Sort-Object Name -Descending
    if ($cands) { $bt = $cands[0].FullName }
}
if (-not $bt) { throw '未找到 build-tools（需含 aapt.exe 与 lib\dx.jar）。请设置 ANDROID_HOME 或 BUILD_TOOLS 环境变量' }

$androidJar = $env:ANDROID_JAR
if (-not $androidJar -and $sdk) {
    $p = Get-ChildItem (Join-Path $sdk 'platforms') -Directory -ErrorAction SilentlyContinue |
        Sort-Object Name -Descending | Select-Object -First 1
    if ($p) { $androidJar = Join-Path $p.FullName 'android.jar' }
}
if (-not $androidJar -or -not (Test-Path $androidJar)) { throw '未找到 android.jar。请设置 ANDROID_HOME 或 ANDROID_JAR' }

# ---- 2) 定位 JDK 工具 ----
$javaBin = ''
if ($env:JAVA_HOME) { $javaBin = Join-Path $env:JAVA_HOME 'bin' }
function Find-Tool($name) {
    $p = Join-Path $javaBin ($name + '.exe')
    if (Test-Path $p) { return $p }
    $c = Get-Command $name -ErrorAction SilentlyContinue
    if ($c) { return $c.Source }
    return $null
}
$javac = Find-Tool 'javac'
$java = Find-Tool 'java'
$keytool = Find-Tool 'keytool'
if (-not $javac -or -not $java) { throw '未找到 javac / java（请设置 JAVA_HOME）' }

# ---- 3) 清理输出目录 ----
if (Test-Path $out) { Remove-Item $out -Recurse -Force }
New-Item -ItemType Directory -Force -Path "$out\gen", "$out\classes", "$out\dex", "$out\apk" | Out-Null

# ---- 4) aapt：打包资源 + Manifest → base.apk，并生成 R.java ----
& "$bt\aapt.exe" package -f -m -J "$out\gen" -M "$srcMain\AndroidManifest.xml" -S "$srcMain\res" `
    -A "$srcMain\assets" -I "$androidJar" -F "$out\apk\base.apk" `
    --min-sdk-version 26 --target-sdk-version 33 --version-code 2 --version-name 1.1.0
if ($LASTEXITCODE -ne 0) { throw 'aapt package 失败' }
Write-Output 'aapt package OK'

# ---- 5) javac：编译 Java 源码（--release 8 以兼容 dx） ----
$sources = @(Get-ChildItem -Path "$srcMain\java\com\kano\tv\quake" -Filter *.java | ForEach-Object { $_.FullName })
$rjava = Join-Path $out 'gen\com\kano\tv\quake\R.java'
if (Test-Path -LiteralPath $rjava) { $sources += $rjava }
& $javac '--release' '8' '-cp' $androidJar '-d' "$out\classes" $sources
if ($LASTEXITCODE -ne 0) { throw 'javac 失败' }
Write-Output 'javac OK'

# ---- 6) dx：class → classes.dex ----
Push-Location "$out\dex"
& $java -Xmx1g -jar "$bt\lib\dx.jar" --dex --min-sdk-version=26 --output="$out\dex\classes.dex" "$out\classes"
Pop-Location
if ($LASTEXITCODE -ne 0) { throw 'dx 失败' }
Write-Output 'dx OK'

# ---- 7) 把 classes.dex 写入 base.apk ----
Add-Type -AssemblyName System.IO.Compression.FileSystem
$zip = [System.IO.Compression.ZipFile]::Open("$out\apk\base.apk", 'Update')
$entry = $zip.CreateEntry('classes.dex', [System.IO.Compression.CompressionLevel]::Optimal)
$es = $entry.Open()
$fs = [System.IO.File]::OpenRead("$out\dex\classes.dex")
$fs.CopyTo($es); $fs.Close(); $es.Close(); $zip.Dispose()
Write-Output 'dex added'

# ---- 8) zipalign + apksigner 签名（首次自动生成 debug keystore） ----
& "$bt\zipalign.exe" -f 4 "$out\apk\base.apk" "$out\apk\aligned.apk" | Out-Null
$ks = Join-Path $root 'debug.keystore'
if (-not (Test-Path $ks)) {
    & $keytool -genkeypair -keystore $ks -alias androiddebugkey -storepass android -keypass android `
        -keyalg RSA -keysize 2048 -validity 10000 -dname 'CN=Android Debug,O=Android,C=US' 2>&1 | Out-Null
}
if (-not (Test-Path $ks)) { throw 'keystore 生成失败' }
& $java -jar "$bt\lib\apksigner.jar" sign --ks $ks --ks-pass pass:android --key-pass pass:android `
    --out "$out\apk\KanoTv.apk" "$out\apk\aligned.apk"
if ($LASTEXITCODE -ne 0) { throw 'apksigner 失败' }
Write-Output "APK 完成：$out\apk\KanoTv.apk"
Get-Item "$out\apk\KanoTv.apk" | Select-Object FullName, Length
