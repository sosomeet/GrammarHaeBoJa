param([switch]$NonInteractiveBuild)

$ErrorActionPreference = 'Stop'
$config = Join-Path $PSScriptRoot 'GrammarHaeBoJa_Project_Path.txt'
$target = Join-Path $PSScriptRoot 'GrammarHaeBoJa-debug.apk'
$previous = Join-Path $PSScriptRoot 'GrammarHaeBoJa-debug.previous.apk'
$log = Join-Path $PSScriptRoot 'GrammarHaeBoJa-build.log'
$info = Join-Path $PSScriptRoot 'GrammarHaeBoJa-build-info.txt'
$stage = Join-Path $PSScriptRoot ('.build-' + [guid]::NewGuid() + '.tmp')
$published = $false

function Test-AndroidProject([string]$Directory) {
    if (-not $Directory -or -not (Test-Path -LiteralPath $Directory -PathType Container)) {
        return $false
    }
    return (Test-Path -LiteralPath (Join-Path $Directory 'gradlew.bat') -PathType Leaf) -and
        (Test-Path -LiteralPath (Join-Path $Directory 'app/src/main/AndroidManifest.xml') -PathType Leaf)
}

try {
    Write-Host 'GrammarHaeBoJa - Reusable APK Builder'
    $project = if (Test-Path -LiteralPath $config -PathType Leaf) {
        ([string](Get-Content -LiteralPath $config -TotalCount 1)).Trim()
    }
    if (-not (Test-AndroidProject $project)) { $project = Split-Path -Parent $PSScriptRoot }
    while (-not (Test-AndroidProject $project)) {
        if ($NonInteractiveBuild) { throw 'Set the Android project path in GrammarHaeBoJa_Project_Path.txt.' }
        $project = (Read-Host 'Android project directory (or Q to quit)').Trim().Trim('"')
        if ($project -ieq 'Q') { exit 1 }
    }
    $project = (Resolve-Path -LiteralPath $project).ProviderPath
    Set-Content -LiteralPath $config -Value $project -Encoding UTF8

    if (-not $env:JAVA_HOME -and -not (Get-Command java.exe -ErrorAction SilentlyContinue)) {
        $studioJava = Join-Path $env:ProgramFiles 'Android/Android Studio/jbr'
        if (Test-Path -LiteralPath (Join-Path $studioJava 'bin/java.exe')) { $env:JAVA_HOME = $studioJava }
        else { throw 'Java was not found. Install JDK 17 or set JAVA_HOME.' }
    }
    if ($env:JAVA_HOME -and -not (Test-Path -LiteralPath (Join-Path $env:JAVA_HOME 'bin/java.exe'))) {
        throw 'JAVA_HOME does not point to a Java installation.'
    }
    if (-not $env:ANDROID_HOME -and -not $env:ANDROID_SDK_ROOT) {
        $defaultSdk = Join-Path $env:LOCALAPPDATA 'Android/Sdk'
        if (Test-Path -LiteralPath $defaultSdk -PathType Container) { $env:ANDROID_HOME = $defaultSdk }
    }

    Write-Host "Project: $project"
    Write-Host "Building Debug APK. Log: $log"
    Push-Location -LiteralPath $project
    try {
        # Gradle writes build diagnostics to both streams. Preserve them and check its exit code.
        $ErrorActionPreference = 'Continue'
        & (Join-Path $project 'gradlew.bat') :app:clean :app:assembleDebug --no-daemon --console=plain *> $log
        $gradleExit = $LASTEXITCODE
    } finally {
        $ErrorActionPreference = 'Stop'
        Pop-Location
    }
    if ($gradleExit -ne 0) {
        Get-Content -LiteralPath $log -Tail 35 | Write-Host
        throw "Gradle failed with exit code $gradleExit."
    }

    $source = Join-Path $project 'app/build/outputs/apk/debug/app-debug.apk'
    Copy-Item -LiteralPath $source -Destination $stage
    $size = (Get-Item -LiteralPath $stage).Length
    if ($size -eq 0) { throw 'Gradle produced an empty APK.' }
    $sha256 = [System.Security.Cryptography.SHA256]::Create()
    try {
        $apkStream = [System.IO.File]::OpenRead($stage)
        try { $hash = [BitConverter]::ToString($sha256.ComputeHash($apkStream)).Replace('-', '') }
        finally { $apkStream.Dispose() }
    } finally { $sha256.Dispose() }
    if (Test-Path -LiteralPath $target -PathType Leaf) {
        [System.IO.File]::Replace($stage, $target, $previous)
    } else {
        [System.IO.File]::Move($stage, $target)
    }
    $published = $true
    @(
        'GrammarHaeBoJa Debug APK build'
        "Project: $project"
        "Timestamp: $([DateTimeOffset]::Now.ToString('o'))"
        "APK: $target"
        "Size: $size bytes"
        "SHA-256: $hash"
    ) | Set-Content -LiteralPath $info -Encoding UTF8
    Write-Host "APK: $target"
    Write-Host "Build info: $info"
    exit 0
} catch {
    Write-Host "[ERROR] $($_.Exception.Message)"
    if ($published) { Write-Host "APK was saved to $target." }
    else { Write-Host 'The existing APK has been kept.' }
    exit 1
} finally {
    if (Test-Path -LiteralPath $stage -PathType Leaf) {
        Remove-Item -LiteralPath $stage -ErrorAction SilentlyContinue
    }
}
