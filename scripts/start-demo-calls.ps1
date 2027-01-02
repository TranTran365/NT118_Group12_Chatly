param(
    [switch]$Configure,
    [switch]$PairOnly,
    [string]$StateDir
)

# Only for local Android debug demos. Never print ServerSecret or pairing keys.
$projectRoot = Split-Path -Parent $PSScriptRoot
if (-not $StateDir) { $StateDir = Join-Path $projectRoot '.gradle-user\demo-calls' }
$configPath = Join-Path $StateDir 'config.json'
$secretPath = Join-Path $StateDir 'secrets.clixml'
$serverDir = Join-Path $PSScriptRoot 'zego-demo-server'
$appPackage = 'com.group12.chatly'

if ($env:OS -ne 'Windows_NT') { throw 'This setup script uses Windows user-bound encryption.' }

function Reveal-SecureString([System.Security.SecureString]$value) {
    $pointer = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($value)
    try { return [Runtime.InteropServices.Marshal]::PtrToStringBSTR($pointer) }
    finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($pointer) }
}

function Find-Adb {
    $command = Get-Command adb.exe -ErrorAction SilentlyContinue
    if ($command) { return $command.Source }
    $candidates = @()
    if ($env:ANDROID_HOME) { $candidates += (Join-Path $env:ANDROID_HOME 'platform-tools\adb.exe') }
    if ($env:ANDROID_SDK_ROOT) { $candidates += (Join-Path $env:ANDROID_SDK_ROOT 'platform-tools\adb.exe') }
    if ($env:LOCALAPPDATA) { $candidates += (Join-Path $env:LOCALAPPDATA 'Android\Sdk\platform-tools\adb.exe') }
    foreach ($candidate in $candidates) {
        if (Test-Path -LiteralPath $candidate) { return $candidate }
    }
    throw 'adb.exe not found. Install Android SDK Platform-Tools or add adb to PATH.'
}

if ($Configure -or -not (Test-Path -LiteralPath $configPath) -or -not (Test-Path -LiteralPath $secretPath)) {
    $firebasePath = Join-Path $projectRoot 'app\google-services.json'
    if (-not (Test-Path -LiteralPath $firebasePath)) { throw 'Missing app/google-services.json.' }
    try { $firebaseConfig = Get-Content -LiteralPath $firebasePath -Raw -Encoding UTF8 -ErrorAction Stop | ConvertFrom-Json -ErrorAction Stop }
    catch { throw 'app/google-services.json is not valid JSON.' }
    $projectId = [string]$firebaseConfig.project_info.project_id
    $androidClient = @($firebaseConfig.client | Where-Object {
        $_.client_info.android_client_info.package_name -eq $appPackage
    })
    if ($projectId -notmatch '^[a-z0-9][a-z0-9-]{1,61}$' -or $androidClient.Count -eq 0) {
        throw 'Firebase configuration must match com.group12.chatly and contain a project ID.'
    }

    Write-Host 'One-time setup: obtain the App ID and Server Secret from ZEGOCLOUD Console.'
    $appIdInput = Read-Host 'ZEGOCLOUD App ID'
    [long]$appId = 0
    if (-not [long]::TryParse($appIdInput, [ref]$appId) -or $appId -le 0 -or $appId -gt 4294967295) {
        throw 'App ID must be a positive 32-bit number.'
    }
    $uidInput = Read-Host 'Optional: restrict to Firebase UIDs (comma-separated), or press Enter for all signed-in demo users'
    $uids = @($uidInput -split '[,\s]+' | Where-Object { $_ } | Select-Object -Unique)
    if (@($uids | Where-Object { $_ -cnotmatch '^[A-Za-z0-9_]{1,64}$' }).Count -gt 0) {
        throw 'UIDs must contain only letters, digits or underscore (up to 64 characters).'
    }
    $serverSecret = Read-Host 'ZEGOCLOUD Server Secret (input hidden)' -AsSecureString
    $secretText = Reveal-SecureString $serverSecret
    try {
        if ([Text.Encoding]::UTF8.GetByteCount($secretText) -ne 32) { throw 'Server Secret must be 32 UTF-8 bytes.' }
    } finally { $secretText = $null }

    $randomBytes = New-Object byte[] 32
    $rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
    try { $rng.GetBytes($randomBytes) } finally { $rng.Dispose() }
    $pairHex = [BitConverter]::ToString($randomBytes).Replace('-', '').ToLowerInvariant()
    [Array]::Clear($randomBytes, 0, $randomBytes.Length)
    $pairSecret = ConvertTo-SecureString $pairHex -AsPlainText -Force
    $pairHex = $null
    New-Item -ItemType Directory -Path $StateDir -Force | Out-Null
    $secretTemp = Join-Path $StateDir 'secrets.new.clixml'
    $configTemp = Join-Path $StateDir 'config.new.json'
    [PSCustomObject]@{ ServerSecret = $serverSecret; PairKey = $pairSecret } |
        Export-Clixml -LiteralPath $secretTemp -ErrorAction Stop
    [PSCustomObject]@{ appId = $appId; projectId = $projectId; allowedUids = $uids } |
        ConvertTo-Json | Set-Content -LiteralPath $configTemp -Encoding UTF8 -ErrorAction Stop
    Move-Item -LiteralPath $secretTemp -Destination $secretPath -Force -ErrorAction Stop
    Move-Item -LiteralPath $configTemp -Destination $configPath -Force -ErrorAction Stop
    Write-Host 'Saved local settings. Secrets are encrypted for this Windows user and computer.'
}

$config = Get-Content -LiteralPath $configPath -Raw -Encoding UTF8 -ErrorAction Stop | ConvertFrom-Json -ErrorAction Stop
$secrets = Import-Clixml -LiteralPath $secretPath -ErrorAction Stop
if ($secrets.ServerSecret -isnot [System.Security.SecureString] -or
    $secrets.PairKey -isnot [System.Security.SecureString]) {
    throw 'Cannot read encrypted settings. Run this script with -Configure under this Windows account.'
}
$pairKey = Reveal-SecureString $secrets.PairKey
if ($pairKey -cnotmatch '^[a-f0-9]{64}$') { throw 'Invalid pairing key. Run with -Configure.' }

$adb = Find-Adb
$devices = @(& $adb devices | Select-Object -Skip 1 | ForEach-Object {
    if ($_ -match '^(\S+)\s+device\s*$') { $matches[1] }
})
if ($devices.Count -eq 0) {
    Write-Host 'No authorized Android device found. Connect a device or emulator, then run with -PairOnly.'
}
foreach ($device in $devices) {
    & $adb -s $device shell run-as $appPackage id 2>$null | Out-Null
    if ($LASTEXITCODE -ne 0) {
        Write-Host "[$device] Install the latest Chatly debug build, then rerun with -PairOnly."
        continue
    }
    & $adb -s $device shell run-as $appPackage mkdir -p no_backup 2>$null | Out-Null
    if ($LASTEXITCODE -ne 0) { Write-Host "[$device] Could not prepare app-private storage."; continue }
    $existing = @(& $adb -s $device reverse --list 2>$null | Where-Object { $_ -match '\btcp:8765\s+tcp:8765\s*$' })
    if ($existing.Count -eq 0) {
        & $adb -s $device reverse --no-rebind tcp:8765 tcp:8765 2>$null | Out-Null
        if ($LASTEXITCODE -ne 0) { Write-Host "[$device] Port 8765 is already in use or adb reverse failed."; continue }
    }
    $pairKey | & $adb -s $device shell run-as $appPackage tee no_backup/demo-call-key 2>$null | Out-Null
    if ($LASTEXITCODE -ne 0) { Write-Host "[$device] Could not pair the debug app."; continue }
    Write-Host "[$device] Debug app paired for automatic demo tokens."
}

if ($PairOnly) { $pairKey = $null; return }

$node = Get-Command node.exe -ErrorAction SilentlyContinue
$npm = Get-Command npm.cmd -ErrorAction SilentlyContinue
if (-not $node -or -not $npm) { throw 'Node.js 18+ and npm are required.' }
$nodeVersion = & $node.Source --version
if ($LASTEXITCODE -ne 0 -or $nodeVersion -notmatch '^v(\d+)\.' -or [int]$matches[1] -lt 18) {
    throw 'Node.js 18+ and npm are required.'
}
if (-not (Test-Path -LiteralPath (Join-Path $serverDir 'node_modules\jsonwebtoken\package.json'))) {
    Write-Host 'Installing local demo-call dependencies (first run only)...'
    & $npm.Source ci --prefix $serverDir --no-audit --no-fund --ignore-scripts
    if ($LASTEXITCODE -ne 0) { throw 'Could not install demo-call dependencies.' }
}

$previousConfigEnv = $env:CHATLY_DEMO_CALL_CONFIG
$previousSecretEnv = $env:CHATLY_ZEGO_SERVER_SECRET
$previousPairEnv = $env:CHATLY_DEMO_PAIR_KEY
try {
    $env:CHATLY_DEMO_CALL_CONFIG = (Resolve-Path -LiteralPath $configPath).Path
    $env:CHATLY_ZEGO_SERVER_SECRET = Reveal-SecureString $secrets.ServerSecret
    $env:CHATLY_DEMO_PAIR_KEY = $pairKey
    Write-Host 'Keep this terminal open while demonstrating calls.'
    & $node.Source (Join-Path $serverDir 'server.cjs')
    if ($LASTEXITCODE -ne 0) { throw 'The demo-call service exited with an error.' }
} finally {
    $env:CHATLY_DEMO_CALL_CONFIG = $previousConfigEnv
    $env:CHATLY_ZEGO_SERVER_SECRET = $previousSecretEnv
    $env:CHATLY_DEMO_PAIR_KEY = $previousPairEnv
    $pairKey = $null
}
