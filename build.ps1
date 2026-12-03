$ErrorActionPreference = 'Stop'

$PROJ = $PSScriptRoot
$JDK = if ($env:JAVA_HOME) { $env:JAVA_HOME } else { throw "Please set JAVA_HOME to your JDK 17+ directory." }
$SDK = if ($env:ANDROID_HOME) { $env:ANDROID_HOME } else { throw "Please set ANDROID_HOME to your Android SDK directory." }

$BUILD_TOOLS = Get-ChildItem "$SDK\build-tools" -Directory | Sort-Object Name -Descending | Select-Object -First 1 -ExpandProperty FullName
if (-not $BUILD_TOOLS) { throw "No Android build-tools found under $SDK\build-tools" }

$AAPT2 = "$BUILD_TOOLS\aapt2.exe"
$D8 = "$BUILD_TOOLS\d8.bat"
$ZIPALIGN = "$BUILD_TOOLS\zipalign.exe"
$APKSIGNER = "$BUILD_TOOLS\apksigner.bat"
$ANDROID_JAR = "$SDK\platforms\android-27\android.jar"
if (-not (Test-Path $ANDROID_JAR)) { throw "android-27 platform not found at $ANDROID_JAR" }

$BUILD = "$PROJ\build"
if (Test-Path $BUILD) { Remove-Item -Recurse -Force $BUILD }
New-Item -ItemType Directory -Force -Path "$BUILD\gen", "$BUILD\classes", "$BUILD\dex" | Out-Null

& $AAPT2 compile --dir "$PROJ\res" -o "$BUILD\res.zip"
if ($LASTEXITCODE -ne 0) { throw "aapt2 compile failed" }

& $AAPT2 link -o "$BUILD\app-unaligned.apk" -I $ANDROID_JAR --manifest "$PROJ\AndroidManifest.xml" --java "$BUILD\gen" "$BUILD\res.zip" --auto-add-overlay
if ($LASTEXITCODE -ne 0) { throw "aapt2 link failed" }

$javaFiles = @(Get-ChildItem -Recurse -Path "$BUILD\gen", "$PROJ\src" -Filter *.java | Select-Object -ExpandProperty FullName)
& "$JDK\bin\javac.exe" -encoding UTF-8 --release 8 -cp $ANDROID_JAR -d "$BUILD\classes" $javaFiles
if ($LASTEXITCODE -ne 0) { throw "javac failed" }

$classFiles = @(Get-ChildItem -Recurse -Path "$BUILD\classes" -Filter *.class | Select-Object -ExpandProperty FullName)
& $D8 --min-api 26 --lib $ANDROID_JAR --output "$BUILD\dex" $classFiles
if ($LASTEXITCODE -ne 0) { throw "d8 failed" }

Push-Location "$BUILD\dex"
& "$JDK\bin\jar.exe" uf "$BUILD\app-unaligned.apk" classes.dex
Pop-Location
if ($LASTEXITCODE -ne 0) { throw "jar uf failed" }

& $ZIPALIGN -f -p 4 "$BUILD\app-unaligned.apk" "$BUILD\app-aligned.apk"
if ($LASTEXITCODE -ne 0) { throw "zipalign failed" }

$KS = "$PROJ\debug.keystore"
if (-not (Test-Path $KS)) {
    & "$JDK\bin\keytool.exe" -genkeypair -v -keystore $KS -storepass android -alias androiddebugkey -keypass android -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=EinkNews,O=User,C=TW"
    if ($LASTEXITCODE -ne 0) { throw "keytool failed" }
}
& $APKSIGNER sign --ks $KS --ks-pass pass:android --key-pass pass:android --out "$BUILD\eink-news.apk" "$BUILD\app-aligned.apk"
if ($LASTEXITCODE -ne 0) { throw "apksigner failed" }

$apkInfo = Get-Item "$BUILD\eink-news.apk"
Write-Host "SUCCESS! Built: $($apkInfo.FullName) ($($apkInfo.Length) bytes)"
