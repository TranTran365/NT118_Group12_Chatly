param()

# Local preflight only: never prints Firebase keys, tokens or account details.
$projectRoot = Split-Path -Parent $PSScriptRoot
$errorsFound = 0

function Report-Check([string]$status, [string]$message) {
    Write-Host "[$status] $message"
}

$wrapper = Join-Path $projectRoot 'gradlew.bat'
if (Test-Path -LiteralPath $wrapper) {
    Report-Check 'OK' 'Gradle wrapper found.'
} else {
    Report-Check 'ERROR' 'gradlew.bat is missing.'
    $errorsFound++
}

$java = if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME 'bin\java.exe' } else { $null }
if (($java -and (Test-Path -LiteralPath $java)) -or (Get-Command java -ErrorAction SilentlyContinue)) {
    Report-Check 'OK' 'Java found. Use JDK 21 for this project.'
} else {
    Report-Check 'ERROR' 'Java not found. Install JDK 21 and set JAVA_HOME.'
    $errorsFound++
}

$firebasePath = Join-Path $projectRoot 'app\google-services.json'
if (-not (Test-Path -LiteralPath $firebasePath)) {
    Report-Check 'ERROR' 'app/google-services.json is missing; Firebase features cannot be demonstrated.'
    $errorsFound++
} else {
    try {
        $config = Get-Content -LiteralPath $firebasePath -Raw -Encoding utf8 | ConvertFrom-Json -ErrorAction Stop
        $androidClients = @($config.client | Where-Object {
            $_.client_info.android_client_info.package_name -eq 'com.group12.chatly'
        })
        if ($androidClients.Count -eq 0) {
            Report-Check 'ERROR' 'Firebase config has no client for com.group12.chatly.'
            $errorsFound++
        } else {
            Report-Check 'OK' 'Firebase config includes com.group12.chatly.'
            $webClients = @($androidClients | ForEach-Object { $_.oauth_client } | Where-Object { $_.client_type -eq 3 })
            if ($webClients.Count -gt 0) {
                Report-Check 'OK' 'Firebase config contains a web OAuth client.'
            } else {
                Report-Check 'WARN' 'Web OAuth client missing; Google sign-in needs further configuration.'
            }
        }
    } catch {
        Report-Check 'ERROR' 'Firebase config is not valid JSON.'
        $errorsFound++
    }
}

$apk = Join-Path $projectRoot 'app\build\outputs\apk\debug\app-debug.apk'
if (Test-Path -LiteralPath $apk) {
    Report-Check 'OK' 'Debug APK found. Rebuild after changing source or configuration.'
} else {
    Report-Check 'WARN' 'Debug APK not found; run .\gradlew.bat :app:assembleDebug.'
}

$mapsStrings = Join-Path $projectRoot 'app\src\main\res\values\strings.xml'
if (Select-String -LiteralPath $mapsStrings -Pattern 'YOUR_GOOGLE_MAPS_API_KEY' -Quiet -ErrorAction SilentlyContinue) {
    Report-Check 'WARN' 'Maps key is a placeholder; plan to open shared locations in an external map app.'
}

Report-Check 'INFO' 'Manually verify Firebase services, rules, two accounts, devices, and call tokens before the demo.'
if ($errorsFound -gt 0) { exit 1 }
exit 0
