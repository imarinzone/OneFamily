#!/usr/bin/env bash
set -euo pipefail

# One Family — Interactive Self-Hosting Setup Script (macOS / Linux)
# Validates app/google-services.json, configures your custom named Firestore database ID,
# extracts Android signing SHA-1/SHA-256 fingerprints, and optionally deploys firestore.rules.

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "${REPO_ROOT}"

PACKAGE_NAME="com.aistudio.onefamily.xpqrmk"
GOOGLE_SERVICES_PATH="app/google-services.json"

echo "================================================================"
echo "  One Family — Self-Hosting Setup Wizard"
echo "================================================================"
echo ""

# 1. Validate app/google-services.json
if [[ ! -f "${GOOGLE_SERVICES_PATH}" ]]; then
  echo "[!] ${GOOGLE_SERVICES_PATH} not found."
  echo "    1. Open Firebase Console -> Project Settings -> Add Android App"
  echo "    2. Use Package Name: ${PACKAGE_NAME}"
  echo "    3. Enable Google Sign-In under Authentication -> Sign-in method"
  echo "    4. Download google-services.json and save it to: ${REPO_ROOT}/${GOOGLE_SERVICES_PATH}"
  echo "    (See app/google-services.json.example and SELF_HOSTING.md for details.)"
  exit 1
fi

DETECTED_PROJECT_ID=""
if command -v python3 >/dev/null 2>&1; then
  DETECTED_PROJECT_ID="$(python3 - << 'PYEOF'
import json, sys
path = "app/google-services.json"
try:
    with open(path, "r", encoding="utf-8") as f:
        data = json.load(f)
except Exception as e:
    print(f"ERROR: Invalid JSON in {path}: {e}", file=sys.stderr)
    sys.exit(2)

project_id = data.get("project_info", {}).get("project_id", "").strip()
clients = data.get("client", [])
matched = [
    c for c in clients
    if c.get("client_info", {}).get("android_client_info", {}).get("package_name") == "com.aistudio.onefamily.xpqrmk"
]
if not matched:
    print("WARN: Package name com.aistudio.onefamily.xpqrmk was not found in app/google-services.json!", file=sys.stderr)
target = matched[0] if matched else (clients[0] if clients else {})
oauth = target.get("oauth_client", []) + target.get("services", {}).get("appinvite_service", {}).get("other_platform_oauth_client", [])
has_web = any(o.get("client_type") == 3 for o in oauth)
if not has_web:
    print("WARN: No OAuth Web Client ID (client_type: 3) found! Enable Google Sign-In in Firebase Console, add your SHA-1, and re-download google-services.json.", file=sys.stderr)
print(project_id)
PYEOF
)"
fi

echo "Step 1: Firebase Project & Named Firestore Database"
read -rp "Firebase Project ID [${DETECTED_PROJECT_ID}]: " INPUT_PROJECT_ID
PROJECT_ID="${INPUT_PROJECT_ID:-${DETECTED_PROJECT_ID}}"
if [[ -z "${PROJECT_ID}" ]]; then
  echo "[!] Firebase Project ID is required."
  exit 1
fi

read -rp "Custom Named Firestore Database ID (e.g., onefamily-prod): " FIRESTORE_DB_ID
FIRESTORE_DB_ID="$(echo "${FIRESTORE_DB_ID}" | tr -d '[:space:]')"
if [[ -z "${FIRESTORE_DB_ID}" || "${FIRESTORE_DB_ID}" == "(default)" ]]; then
  echo "[!] Please enter a custom named Firestore database ID (such as onefamily-prod)."
  exit 1
fi

# 2. Write / update local .env
echo ""
echo "Step 2: Writing local .env with FIRESTORE_DATABASE_ID=${FIRESTORE_DB_ID}..."
if [[ -f ".env" ]]; then
  grep -v '^FIRESTORE_DATABASE_ID=' .env > .env.tmp || true
  mv .env.tmp .env
fi
echo "FIRESTORE_DATABASE_ID=${FIRESTORE_DB_ID}" >> .env
echo "  ✓ Updated .env"

# 3. Generate local firebase.selfhost.json for deploying firestore.rules to the custom named DB
cat << EOF > firebase.selfhost.json
{
  "firestore": {
    "database": "${FIRESTORE_DB_ID}",
    "rules": "firestore.rules"
  }
}
EOF
echo "  ✓ Generated firebase.selfhost.json targeting database '${FIRESTORE_DB_ID}'"

# 4. Inspect or create debug.keystore & print SHA-1 / SHA-256
echo ""
echo "Step 3: Signing Certificate Fingerprints (add SHA-1 to Firebase Console)"
if command -v keytool >/dev/null 2>&1; then
  if [[ ! -f "debug.keystore" ]]; then
    echo "  Generating local debug.keystore..."
    keytool -genkeypair -v \
      -keystore debug.keystore \
      -storepass android \
      -alias androiddebugkey \
      -keypass android \
      -keyalg RSA -keysize 2048 -validity 10000 \
      -dname "CN=OneFamily SelfHost Debug,O=SelfHost,C=US" >/dev/null 2>&1
  fi
  echo ""
  echo "  --- Debug Keystore (debug.keystore) ---"
  keytool -list -v -keystore debug.keystore -storepass android -alias androiddebugkey | grep -E "SHA1:|SHA256:" || true

  if [[ -f "my-upload-key.jks" ]]; then
    echo ""
    echo "  --- Release Keystore (my-upload-key.jks) ---"
    read -rsp "  Enter store password for my-upload-key.jks (or press Enter to skip): " REL_PASS
    echo ""
    if [[ -n "${REL_PASS}" ]]; then
      keytool -list -v -keystore my-upload-key.jks -storepass "${REL_PASS}" | grep -E "Alias name:|SHA1:|SHA256:" || true
    fi
  fi
else
  echo "  [!] 'keytool' not found in PATH. Install JDK 17+ or open the app -> Use Your Own Firebase to copy the live SHA-1."
fi

# 5. Optional: Deploy Firestore Security Rules
echo ""
echo "Step 4: Deploy Zero-Trust Firestore Security Rules"
read -rp "Deploy firestore.rules to project '${PROJECT_ID}' database '${FIRESTORE_DB_ID}' now? [y/N]: " DEPLOY_CHOICE
if [[ "${DEPLOY_CHOICE}" =~ ^[Yy]$ ]]; then
  if command -v firebase >/dev/null 2>&1; then
    firebase deploy --only firestore:rules --config firebase.selfhost.json --project "${PROJECT_ID}"
  elif command -v npx >/dev/null 2>&1; then
    npx firebase-tools deploy --only firestore:rules --config firebase.selfhost.json --project "${PROJECT_ID}"
  else
    echo "  [!] Neither 'firebase' nor 'npx' is installed. Install Node.js and run:"
    echo "      npx firebase-tools login"
    echo "      npx firebase-tools deploy --only firestore:rules --config firebase.selfhost.json --project ${PROJECT_ID}"
  fi
else
  echo "  Skipped rules deploy. You can deploy later with:"
  echo "    npx firebase-tools deploy --only firestore:rules --config firebase.selfhost.json --project ${PROJECT_ID}"
fi

echo ""
echo "================================================================"
echo "  Self-Host Local Configuration Complete!"
echo "================================================================"
echo "Next steps:"
echo "  1. Confirm the SHA-1 fingerprint above is added in Firebase Console"
echo "     (Project Settings -> Your Android App: ${PACKAGE_NAME})."
echo "  2. Build your APK locally:"
echo "       gradle assembleDebug -PFIRESTORE_DATABASE_ID=${FIRESTORE_DB_ID}"
echo "     (or open this folder in Android Studio and click Run)."
echo "  3. Or push to your GitHub fork and run 'Self-Host One Family APK Builder' in Actions!"
