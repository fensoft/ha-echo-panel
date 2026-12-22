param(
    [string]$ToolRoot = (Join-Path $PSScriptRoot '../../RT3_to_android/tools'),
    [string]$Jdk = (Join-Path $ToolRoot 'jdk/jdk-17.0.21.1+2'),
    [string]$BuildTools = (Join-Path $ToolRoot 'android-build-tools/android-15'),
    [string]$AndroidJar = (Join-Path $ToolRoot 'android-platform/android-10/android.jar')
)
$ErrorActionPreference = 'Stop'

# Fetch and verify the cached MQTT dependency.
$mqtt = Join-Path $PSScriptRoot 'libs/paho-mqtt-1.2.5.jar'
$mqttHash = '59914287adac506a28d5e8172eed262a22605f3df4d426b9d92f41dae2448185'
if (-not (Test-Path -LiteralPath $mqtt)) {
    New-Item -ItemType Directory -Force (Split-Path $mqtt -Parent) | Out-Null
    $download = "$mqtt.$([Guid]::NewGuid().ToString('N')).download"
    try {
        Invoke-WebRequest -UseBasicParsing -Uri 'https://repo.maven.apache.org/maven2/org/eclipse/paho/org.eclipse.paho.client.mqttv3/1.2.5/org.eclipse.paho.client.mqttv3-1.2.5.jar' -OutFile $download
        if ((Get-FileHash -LiteralPath $download -Algorithm SHA256).Hash -ne $mqttHash) {
            throw 'Downloaded Paho MQTT checksum mismatch.'
        }
        Move-Item -LiteralPath $download -Destination $mqtt
    } finally {
        if (Test-Path -LiteralPath $download) {
            Remove-Item -LiteralPath $download -Force
        }
    }
}
if ((Get-FileHash -LiteralPath $mqtt -Algorithm SHA256).Hash -ne $mqttHash) {
    throw 'Cached Paho MQTT checksum mismatch. Remove the local JAR and rebuild to download it again.'
}
& (Join-Path $PSScriptRoot 'tests/Test-Translations.ps1')

function Invoke-Checked([string]$Exe, [string[]]$Arguments) {
    & $Exe @Arguments
    if ($LASTEXITCODE -ne 0) {
        throw "$Exe failed with exit code $LASTEXITCODE"
    }
}

# Prepare isolated compilation output and host-test tooling.
$work = Join-Path $PSScriptRoot '../work'
$build = Join-Path $work 'build'
# Use a fresh compile directory per run so renamed/deleted classes never leak into an APK.
$compile = Join-Path $build ([Guid]::NewGuid().ToString('N'))
$classes = Join-Path $compile 'classes'
$tests = Join-Path $compile 'tests'
$dex = Join-Path $compile 'dex'
New-Item -ItemType Directory -Force $build, $classes, $tests, $dex | Out-Null
$java = Join-Path $Jdk 'bin/java.exe'
$javac = Join-Path $Jdk 'bin/javac.exe'
Invoke-Checked $javac @(
    '-encoding',
    'UTF-8',
    '-d',
    $tests,
    (Join-Path $PSScriptRoot 'src/com/fensoft/echopanel/AutoReturnPolicy.java'),
    (Join-Path $PSScriptRoot 'tests/AutoReturnPolicyTest.java')
)
Invoke-Checked $java @('-cp', $tests, 'AutoReturnPolicyTest')
Invoke-Checked $javac @(
    '-encoding',
    'UTF-8',
    '-d',
    $tests,
    (Join-Path $PSScriptRoot 'src/com/fensoft/echopanel/PermissionStatus.java'),
    (Join-Path $PSScriptRoot 'tests/PermissionStatusTest.java')
)
Invoke-Checked $java @('-cp', $tests, 'PermissionStatusTest')
Invoke-Checked $javac @(
    '-encoding',
    'UTF-8',
    '-d',
    $tests,
    (Join-Path $PSScriptRoot 'src/com/fensoft/echopanel/LanguagePolicy.java'),
    (Join-Path $PSScriptRoot 'tests/LanguagePolicyTest.java')
)
Invoke-Checked $java @('-cp', $tests, 'LanguagePolicyTest')
$model = Join-Path $PSScriptRoot 'src/com/fensoft/echopanel/Catalog.java'
Invoke-Checked $javac @(
    '-encoding',
    'UTF-8',
    '-d',
    $tests,
    (Join-Path $PSScriptRoot 'src/com/fensoft/echopanel/PresenceLightPolicy.java'),
    (Join-Path $PSScriptRoot 'tests/PresenceLightPolicyTest.java')
)
Invoke-Checked $java @('-cp', $tests, 'PresenceLightPolicyTest')
Invoke-Checked $javac @(
    '-encoding',
    'UTF-8',
    '-d',
    $tests,
    (Join-Path $PSScriptRoot 'src/com/fensoft/echopanel/AlexaPolicy.java'),
    (Join-Path $PSScriptRoot 'tests/AlexaPolicyTest.java')
)
Invoke-Checked $java @('-cp', $tests, 'AlexaPolicyTest')
Invoke-Checked $javac @(
    '-encoding',
    'UTF-8',
    '-d',
    $tests,
    $model,
    (Join-Path $PSScriptRoot 'tests/CatalogTest.java')
)
Invoke-Checked $java @('-cp', $tests, 'CatalogTest')
Invoke-Checked $javac @(
    '-encoding',
    'UTF-8',
    '-d',
    $tests,
    (Join-Path $PSScriptRoot 'src/com/fensoft/echopanel/SystemUsage.java'),
    (Join-Path $PSScriptRoot 'tests/SystemUsageTest.java')
)
Invoke-Checked $java @('-cp', $tests, 'SystemUsageTest')
Invoke-Checked $javac @('-d', $tests,
    (Join-Path $PSScriptRoot 'src/com/fensoft/echopanel/HdsGuard.java'),
    (Join-Path $PSScriptRoot 'tests/HdsGuardTest.java'))
Invoke-Checked $java @('-cp', $tests, 'HdsGuardTest')
Invoke-Checked $javac @(
    '-encoding',
    'UTF-8',
    '-d',
    $tests,
    (Join-Path $PSScriptRoot 'src/com/fensoft/echopanel/DashboardUrl.java'),
    (Join-Path $PSScriptRoot 'tests/DashboardUrlTest.java')
)
Invoke-Checked $java @('-cp', $tests, 'DashboardUrlTest')
$sources = @(Get-ChildItem (Join-Path $PSScriptRoot 'src') -Recurse -Filter '*.java' | ForEach-Object FullName)
$generated = Join-Path $compile 'generated'
New-Item -ItemType Directory -Force $generated | Out-Null
Invoke-Checked (Join-Path $BuildTools 'aapt.exe') @(
    'package',
    '-f',
    '-m',
    '-M',
    (Join-Path $PSScriptRoot 'AndroidManifest.xml'),
    '-S',
    (Join-Path $PSScriptRoot 'res'),
    '-I',
    $AndroidJar,
    '-J',
    $generated
)
$sources += @(Get-ChildItem $generated -Recurse -Filter '*.java' | ForEach-Object FullName)
Invoke-Checked $javac @(
    '-encoding',
    'UTF-8',
    '-d',
    $tests,
    (Join-Path $PSScriptRoot 'src/com/fensoft/echopanel/DeviceOptions.java'),
    (Join-Path $PSScriptRoot 'tests/DeviceOptionsTest.java')
)
Invoke-Checked $java @('-cp', $tests, 'DeviceOptionsTest')
Invoke-Checked $javac @(
    '-encoding',
    'UTF-8',
    '-d',
    $tests,
    (Join-Path $PSScriptRoot 'src/com/fensoft/echopanel/PanelPolicy.java'),
    (Join-Path $PSScriptRoot 'src/com/fensoft/echopanel/PanelQueue.java'),
    (Join-Path $PSScriptRoot 'src/com/fensoft/echopanel/DashboardUrl.java'),
    (Join-Path $PSScriptRoot 'tests/PanelPolicyTest.java')
)
Invoke-Checked $java @('-cp', $tests, 'PanelPolicyTest')
Invoke-Checked $javac @(
    '-encoding',
    'UTF-8',
    '-d',
    $tests,
    (Join-Path $PSScriptRoot 'src/com/fensoft/echopanel/ComfortPolicy.java'),
    (Join-Path $PSScriptRoot 'tests/ComfortPolicyTest.java')
)
Invoke-Checked $java @('-cp', $tests, 'ComfortPolicyTest')
Invoke-Checked $javac (@('-encoding', 'UTF-8', '--release', '8', '-classpath', "$AndroidJar;$mqtt", '-d', $classes) + $sources)
$jar = Join-Path $build 'classes.jar'
Invoke-Checked (Join-Path $Jdk 'bin/jar.exe') @('cf', $jar, '-C', $classes, '.')
Invoke-Checked $java @(
    '-cp',
    (Join-Path $BuildTools 'lib/d8.jar'),
    'com.android.tools.r8.D8',
    '--min-api',
    '25',
    '--lib',
    $AndroidJar,
    '--output',
    $dex,
    $jar,
    $mqtt
)

# Assemble the Android package and include the MQTT runtime resources.
$unsigned = Join-Path $build 'unsigned.apk'
Invoke-Checked (Join-Path $BuildTools 'aapt.exe') @(
    'package',
    '-f',
    '-M',
    (Join-Path $PSScriptRoot 'AndroidManifest.xml'),
    '-S',
    (Join-Path $PSScriptRoot 'res'),
    '-I',
    $AndroidJar,
    '-F',
    $unsigned
)
Push-Location $dex
try {
    Invoke-Checked (Join-Path $BuildTools 'aapt.exe') @('add', $unsigned, 'classes.dex')
}
finally {
    Pop-Location
}
# Paho uses ResourceBundle and ServiceLoader; D8 only packages classes.
Add-Type -AssemblyName System.IO.Compression.FileSystem
$library = [IO.Compression.ZipFile]::OpenRead($mqtt)
$package = [IO.Compression.ZipFile]::Open($unsigned, [IO.Compression.ZipArchiveMode]::Update)
try {
    foreach ($entry in $library.Entries) {
        if ($entry.FullName.EndsWith('.properties') -or ($entry.FullName.StartsWith('META-INF/services/') -and $entry.Length -gt 0)) {
            $inputStream = $entry.Open()
            $outputStream = $package.CreateEntry($entry.FullName).Open()
            try {
                $inputStream.CopyTo($outputStream)
            } finally {
                $inputStream.Dispose()
                $outputStream.Dispose()
            }
        }
    }
} finally {
    $package.Dispose()
    $library.Dispose()
}

# Align, sign and verify the APK.
$aligned = Join-Path $build 'aligned.apk'
Invoke-Checked (Join-Path $BuildTools 'zipalign.exe') @('-f', '4', $unsigned, $aligned)
$key = $env:ECHO_SIGNING_KEYSTORE
$releaseSigning = -not [string]::IsNullOrWhiteSpace($key)
if ($releaseSigning) {
    if (-not (Test-Path -LiteralPath $key) -or [string]::IsNullOrWhiteSpace($env:ECHO_SIGNING_PASSWORD)) {
        throw 'Signing keystore and ECHO_SIGNING_PASSWORD are required.'
    }
} else {
    $key = Join-Path $work 'signing/local-debug.keystore'
}
if (-not $releaseSigning -and -not (Test-Path -LiteralPath $key)) {
    New-Item -ItemType Directory -Force (Split-Path $key -Parent) | Out-Null
    Invoke-Checked (Join-Path $Jdk 'bin/keytool.exe') @(
        '-genkeypair',
        '-keystore',
        $key,
        '-storepass',
        'android',
        '-keypass',
        'android',
        '-alias',
        'echo-local',
        '-keyalg',
        'RSA',
        '-keysize',
        '2048',
        '-validity',
        '10000',
        '-dname',
        'CN=Echo Panel Local Build',
        '-noprompt'
    )
}
$apk = Join-Path $build 'echo-panel.apk'
$signer = Join-Path $BuildTools 'lib/apksigner.jar'
if ($releaseSigning) {
    Invoke-Checked $java @(
        '-jar',
        $signer,
        'sign',
        '--ks',
        $key,
        '--ks-key-alias',
        'echo-panel',
        '--ks-pass',
        'env:ECHO_SIGNING_PASSWORD',
        '--key-pass',
        'env:ECHO_SIGNING_PASSWORD',
        '--out',
        $apk,
        $aligned
    )
} else {
    Invoke-Checked $java @(
        '-jar',
        $signer,
        'sign',
        '--ks',
        $key,
        '--ks-key-alias',
        'echo-local',
        '--ks-pass',
        'pass:android',
        '--key-pass',
        'pass:android',
        '--out',
        $apk,
        $aligned
    )
}
Invoke-Checked $java @('-jar', $signer, 'verify', '--verbose', $apk)
Write-Output "Built: $apk"
