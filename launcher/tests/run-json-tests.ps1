# Run host-side JSON integration tests against compiled application classes.
param(
    [Parameter(Mandatory = $true)]
    [string]$JsonJar,
    [string]$Jdk = '',
    [string]$AndroidJar = ''
)

$ErrorActionPreference = 'Stop'
if (-not $Jdk) {
    $Jdk = Join-Path $PSScriptRoot '../../../RT3_to_android/tools/jdk/jdk-17.0.21.1+2'
}
$launcher = Split-Path $PSScriptRoot -Parent
$build = Join-Path $launcher '../work/build'
$outputDirectory = Join-Path $build 'json-tests'
New-Item -ItemType Directory -Force $outputDirectory | Out-Null
if (-not $AndroidJar) {
    $AndroidJar = Join-Path $PSScriptRoot '../../../RT3_to_android/tools/android-platform/android-10/android.jar'
}

$classpath = "$(Join-Path $build 'classes.jar');$JsonJar;$AndroidJar"
$tests = @('AlexaMqttTest', 'ConfigTransferTest', 'PanelNoticeTest')
foreach ($testName in $tests) {
    $compilerArguments = @(
        '-encoding', 'UTF-8',
        '-cp', $classpath,
        '-d', $outputDirectory,
        (Join-Path $PSScriptRoot "$testName.java")
    )
    & (Join-Path $Jdk 'bin/javac.exe') @compilerArguments
    if ($LASTEXITCODE -ne 0) {
        throw "Compile failed: $testName"
    }

    & (Join-Path $Jdk 'bin/java.exe') -cp "$outputDirectory;$classpath" $testName
    if ($LASTEXITCODE -ne 0) {
        throw "Test failed: $testName"
    }
}
