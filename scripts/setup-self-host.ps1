<#
.SYNOPSIS
    One Family — Interactive Self-Hosting Setup Script (Windows PowerShell)
.DESCRIPTION
    Validates app\google-services.json, configures your custom named Firestore database ID
    in .env and firebase.selfhost.json, extracts Android signing SHA-1/SHA-256 fingerprints,
    and optionally deploys firestore.rules via Firebase CLI.
#>

$ErrorActionPreference = "Stop"
$RepoRoot = Resolve-Path (Join-Path $PSScriptRoot "..")
Set-Location $RepoRoot

$PackageName = "com.aistudio.onefamily.xpqrmk"
$GoogleServicesPath = Join-Path $RepoRoot "app\google-services.json"

Write-Host "================================================================" -ForegroundColor Cyan
Write-Host "  One Family — Self-Hosting Setup Wizard (PowerShell)" -ForegroundColor Cyan
Write-Host "================================================================" -ForegroundColor Cyan
Write-Host ""

if (-not (Test-Path $GoogleServicesPath)) {
    Write-Host "[!] app\google-services.json not found." -ForegroundColor Red
    Write-Host "    1. Open Firebase Console -> Project Settings -> Add Android App"
    Write-Host "    2. Use Package Name: $PackageName"
    Write-Host "    3. Enable Google Sign-In under Authentication -> Sign-in method"
    Write-Host "    4. Download google-services.json to: $GoogleServicesPath"
    Write-Host "    (See app\google-services.json.example and SELF_HOSTING.md for details.)"
    exit 1
}

try {
    $JsonData = Get-Content -Raw -Path $GoogleServicesPath | ConvertFrom-Json
} catch {
    Write-Host "[!] Invalid JSON in app\google-services.json: $_" -ForegroundColor Red
    exit 1
}

$DetectedProjectId = $JsonData.project_info.project_id
$MatchedClient = $JsonData.client | Where-Object {
    $_.client_info.android_client_info.package_name -eq $PackageName
} | Select-Object -First 1

if (-not $MatchedClient) {
    Write-Host "[WARN] Package name '$PackageName' was not found in app\google-services.json." -ForegroundColor Yellow
    $MatchedClient = $JsonData.client | Select-Object -First 1
}

$OAuthClients = @()
if ($MatchedClient.oauth_client) { $OAuthClients += $MatchedClient.oauth_client }
if ($MatchedClient.services.appinvite_service.other_platform_oauth_client) {
    $OAuthClients += $MatchedClient.services.appinvite_service.other_platform_oauth_client
}
$HasWebClient = ($OAuthClients | Where-Object { $_.client_type -eq 3 }).Count -gt 0
if (-not $HasWebClient) {
    Write-Host "[WARN] No OAuth Web Client ID (client_type: 3) found!" -ForegroundColor Yellow
    Write-Host "       Enable Google Sign-In in Firebase Console, add your SHA-1, and re-download google-services.json." -ForegroundColor Yellow
}

Write-Host "Step 1: Firebase Project & Named Firestore Database" -ForegroundColor Green
$InputProject = Read-Host "Firebase Project ID [$DetectedProjectId]"
$ProjectId = if ([string]::IsNullOrWhiteSpace($InputProject)) { $DetectedProjectId } else { $InputProject.Trim() }
if ([string]::IsNullOrWhiteSpace($ProjectId)) {
    Write-Host "[!] Firebase Project ID is required." -ForegroundColor Red
    exit 1
}

$FirestoreDbId = (Read-Host "Custom Named Firestore Database ID (e.g., onefamily-prod)").Trim()
if ([string]::IsNullOrWhiteSpace($FirestoreDbId) -or $FirestoreDbId -eq "(default)") {
    Write-Host "[!] Please enter a custom named Firestore database ID (such as onefamily-prod)." -ForegroundColor Red
    exit 1
}

Write-Host ""
Write-Host "Step 2: Updating .env and generating firebase.selfhost.json..." -ForegroundColor Green
$EnvPath = Join-Path $RepoRoot ".env"
$ExistingLines = @()
if (Test-Path $EnvPath) {
    $ExistingLines = Get-Content $EnvPath | Where-Object { $_ -notmatch '^FIRESTORE_DATABASE_ID=' }
}
$ExistingLines += "FIRESTORE_DATABASE_ID=$FirestoreDbId"
Set-Content -Path $EnvPath -Value $ExistingLines -Encoding UTF8
Write-Host "  [OK] Updated .env"

$SelfHostFirebaseJson = @{
    firestore = @{
        database = $FirestoreDbId
        rules    = "firestore.rules"
    }
} | ConvertTo-Json -Depth 4
Set-Content -Path (Join-Path $RepoRoot "firebase.selfhost.json") -Value $SelfHostFirebaseJson -Encoding UTF8
Write-Host "  [OK] Generated firebase.selfhost.json targeting '$FirestoreDbId'"

Write-Host ""
Write-Host "Step 3: Signing Certificate Fingerprints (add SHA-1 to Firebase Console)" -ForegroundColor Green
if (Get-Command keytool -ErrorAction SilentlyContinue) {
    $DebugKeystore = Join-Path $RepoRoot "debug.keystore"
    if (-not (Test-Path $DebugKeystore)) {
        Write-Host "  Generating local debug.keystore..."
        & keytool -genkeypair -v -keystore $DebugKeystore -storepass android -alias androiddebugkey -keypass android -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=OneFamily SelfHost Debug,O=SelfHost,C=US" | Out-Null
    }
    Write-Host "  --- Debug Keystore (debug.keystore) ---"
    & keytool -list -v -keystore $DebugKeystore -storepass android -alias androiddebugkey | Select-String -Pattern "SHA1:|SHA256:"
} else {
    Write-Host "  [!] 'keytool' not found in PATH. Install JDK 17+ or copy live SHA-1 from the app's 'Use Your Own Firebase' screen." -ForegroundColor Yellow
}

Write-Host ""
Write-Host "Step 4: Deploy Zero-Trust Firestore Security Rules" -ForegroundColor Green
$DeployAnswer = Read-Host "Deploy firestore.rules to project '$ProjectId' database '$FirestoreDbId' now? [y/N]"
if ($DeployAnswer -match '^[Yy]$') {
    if (Get-Command firebase -ErrorAction SilentlyContinue) {
        & firebase deploy --only firestore:rules --config firebase.selfhost.json --project $ProjectId
    } elseif (Get-Command npx -ErrorAction SilentlyContinue) {
        & npx firebase-tools deploy --only firestore:rules --config firebase.selfhost.json --project $ProjectId
    } else {
        Write-Host "  [!] Install Node.js/Firebase CLI and run:" -ForegroundColor Yellow
        Write-Host "      npx firebase-tools deploy --only firestore:rules --config firebase.selfhost.json --project $ProjectId"
    }
} else {
    Write-Host "  Skipped rules deploy. Run later with:"
    Write-Host "    npx firebase-tools deploy --only firestore:rules --config firebase.selfhost.json --project $ProjectId"
}

Write-Host ""
Write-Host "================================================================" -ForegroundColor Cyan
Write-Host "  Self-Host Setup Complete!" -ForegroundColor Cyan
Write-Host "================================================================" -ForegroundColor Cyan
Write-Host "Next: Build your APK with 'gradle assembleDebug -PFIRESTORE_DATABASE_ID=$FirestoreDbId' or run the GitHub Actions workflow."
