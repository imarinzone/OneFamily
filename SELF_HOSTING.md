# Self-Hosting One Family with Your Own Firebase Account

You can run **One Family** completely on your own private Google Firebase account so your household's financial ledger, budgets, and accounts live exclusively in your own Firestore database.

One Family supports **three self-hosting paths**—choose whichever fits you best:

| Path | Best For | Requires Android Studio? |
| :--- | :--- | :--- |
| **Path A: GitHub Actions Cloud Builder** | Forking the repo and getting your own pre-configured APK automatically | **No** (runs in GitHub cloud) |
| **Path B: In-App Bring-Your-Own-Firebase** | Using an existing One Family APK and pointing it to your Firebase project inside the app | **No** (configure on phone) |
| **Path C: Local CLI Setup & Build** | Developers building locally with Gradle / Android Studio | Optional (JDK + Android SDK) |

> **Offline Local Mode always works** in all builds, even before you finish setting up Firebase.

---

## Part 1: Set Up Your Own Firebase Project (Required Once)

Follow these steps in the [Firebase Console](https://console.firebase.google.com/):

### Step 1.1 — Create a Firebase Project
1. Click **Create a project** (for example: `my-family-finance`).
2. Google Analytics is optional—you can disable it for faster setup.

### Step 1.2 — Enable Google Sign-In
1. In the left sidebar, open **Build → Authentication** and click **Get started**.
2. Open the **Sign-in method** tab and click **Google**.
3. Toggle **Enable**, choose a **Support email**, and click **Save**.

> **Important:** Enable Google Sign-In *before* downloading `google-services.json`, so Firebase includes the required **Web OAuth Client ID (`client_type: 3`)**.

### Step 1.3 — Create Your Custom Named Firestore Database
1. In the left sidebar, open **Build → Firestore Database**.
2. Click **Create database** and create a **named database** (for example: `onefamily-prod`).
   - *Note:* Firebase requires the **Blaze (pay-as-you-go)** plan to create additional named databases beyond `(default)`. Normal family finance usage remains well inside Google Cloud's free daily quota (50,000 reads / 20,000 writes / 1 GiB storage per day). You can also set a $1–$5 billing budget alert in Google Cloud Console for peace of mind.
3. Choose the Cloud Firestore region closest to you and start in **Production mode** (we will deploy One Family's zero-trust rules in Part 2).
4. Write down your exact **Named Database ID** (e.g., `onefamily-prod`).

### Step 1.4 — Register the Android App & SHA-1 Fingerprint
1. Open **Project Settings** (gear icon) → **General** → **Your apps** → click the **Android** icon.
2. Enter the exact **Android package name**:
   ```text
   com.aistudio.onefamily.xpqrmk
   ```
3. Add your APK's **Debug/Release SHA-1 signing certificate fingerprint**:
   - **Using Path B (In-App on an existing APK)?** Open the app → tap **Use Your Own Firebase (Self-Host)** on the Sign-In screen (or **Settings → Account → Self-Host Firebase Backend**) → tap **Copy** next to **SHA-1 Fingerprint**!
   - **Using Path A (GitHub Actions)?** You can register the app first, run the workflow once, copy the **Signing SHA-1** printed in the GitHub Actions job summary, add it in Firebase Console, and re-download `google-services.json` if needed (or pre-generate your own release keystore once — see Step 3.2).
   - **Using Path C (Local CLI)?** Run `./scripts/setup-self-host.sh` (macOS/Linux) or `.\scripts\setup-self-host.ps1` (Windows) to print your local SHA-1 and SHA-256 automatically.
4. Click **Register app**, then click **Download `google-services.json`**.

---

## Part 2: Deploy One Family's Zero-Trust Firestore Security Rules

One Family uses strict zero-trust rules in [`firestore.rules`](firestore.rules) so only signed-in household members can access their own records.

### Option 1 — One-Command CLI Deploy (Recommended)
Run the included setup wizard (it generates a local `firebase.selfhost.json` targeting your custom named database ID and deploys `firestore.rules`):

- **macOS / Linux:**
  ```bash
  chmod +x scripts/setup-self-host.sh
  ./scripts/setup-self-host.sh
  ```
- **Windows (PowerShell):**
  ```powershell
  .\scripts\setup-self-host.ps1
  ```

Or deploy manually with Firebase CLI:
```bash
npx firebase-tools login
# Replace <YOUR_DB_ID> and <YOUR_PROJECT_ID>:
printf '{"firestore":{"database":"<YOUR_DB_ID>","rules":"firestore.rules"}}\n' > firebase.selfhost.json
npx firebase-tools deploy --only firestore:rules --config firebase.selfhost.json --project <YOUR_PROJECT_ID>
```

### Option 2 — Manual Copy-Paste in Firebase Console (Zero CLI Needed)
1. Open **Firebase Console → Firestore Database** and switch the database dropdown at the top to your custom named database (e.g., `onefamily-prod`).
2. Click the **Rules** tab.
3. Open [`firestore.rules`](firestore.rules) in this repository, copy the entire file, paste it into the Rules editor, and click **Publish**.

---

## Part 3: Choose Your Self-Hosting Deployment Path

### Path A: Zero-Code GitHub Actions APK Builder (Recommended for Forking)

Build your own installable Android APK directly in GitHub without installing Android Studio:

1. **Fork this repository** to your own GitHub account (making your fork **Private** is fine and supported).
2. In your fork, go to **Settings → Secrets and variables → Actions** and add these **Repository Secrets**:

   | Secret Name | Required? | What to Paste |
   | :--- | :--- | :--- |
   | `GOOGLE_SERVICES_JSON` | **Yes** | The full contents of your `google-services.json` file (raw JSON or Base64—both are auto-detected!) |
   | `FIRESTORE_DATABASE_ID` | **Yes** | Your custom named Firestore database ID (e.g., `onefamily-prod`) |
   | `KEYSTORE_BASE64` | Optional (for Release APK) | Base64 of your `.jks` keystore so your SHA-1 never changes across updates |
   | `STORE_PASSWORD` | Optional | Password for your `.jks` keystore |
   | `KEY_PASSWORD` | Optional | Key password for your `.jks` keystore |
   | `KEY_ALIAS` | Optional | Alias inside your keystore (defaults to `upload`) |

   > **Tip — Creating a Permanent Release Keystore (1 command):**
   > ```bash
   > keytool -genkeypair -v -keystore my-upload-key.jks -alias upload -keyalg RSA -keysize 2048 -validity 10000
   > keytool -list -v -keystore my-upload-key.jks -alias upload | grep -E "SHA1:|SHA256:"
   > base64 -w 0 my-upload-key.jks   # macOS: base64 -i my-upload-key.jks | tr -d '\n'
   > ```
   > Add the printed SHA-1 to Firebase Console once, paste the base64 output into `KEYSTORE_BASE64`, and every future APK you build will upgrade smoothly with Google Sign-In working out of the box!

3. Go to the **Actions** tab → select **Self-Host One Family APK Builder** → click **Run workflow**.
   - Choose `release` (if you added `KEYSTORE_BASE64`) or `debug` (quickest start).
4. When the workflow finishes:
   - Check the **Job Summary** for your APK's **Signing SHA-1** and verify it is registered in Firebase Console.
   - Download your `.apk` from the **Artifacts** section (or from **Releases** if you checked *Publish GitHub Release*) and install it on your Android phone!

---

### Path B: In-App Bring-Your-Own-Firebase (No Rebuild Needed!)

Already have a prebuilt One Family APK installed? Connect it to your own Firebase account directly on your phone:

1. Open **One Family**.
2. On the **Sign-In screen**, tap **Use Your Own Firebase (Self-Host)** — or if already signed in, open **Settings → Account → Self-Host Firebase Backend**.
3. Under **1. Register APK in Firebase Console**, tap the **Copy** icon next to **Package Name** and **SHA-1 Fingerprint**, and add both to your Firebase Console Android App settings.
4. Enable **Google Sign-In** in Firebase Console, then download `google-services.json` onto your phone.
5. Tap **Import `google-services.json`** in One Family—the app automatically fills your **Project ID**, **Android App ID**, **API Key**, and **Google OAuth Web Client ID**.
6. Type your **Custom Named Firestore Database ID** (e.g., `onefamily-prod`).
7. Tap **Test Connection**:
   - Seeing **"Ready & Protected by Rules"** confirms your project, named database, and zero-trust `firestore.rules` are all live!
8. Tap **Save & Switch Backend**, then tap **Sign in with Google**.
9. Want to switch back later? Open **Self-Host Firebase Backend** and tap **Reset to Default Firebase**.

---

### Path C: Local Build with CLI Setup Script

1. Place your downloaded `google-services.json` at `app/google-services.json` (see `app/google-services.json.example` for format reference).
2. Run the interactive setup wizard:
   - macOS/Linux: `./scripts/setup-self-host.sh`
   - Windows: `.\scripts\setup-self-host.ps1`
3. Build and install:
   ```bash
   ./gradlew assembleDebug
   # Or override the database ID directly on the command line:
   ./gradlew assembleDebug -PFIRESTORE_DATABASE_ID=onefamily-prod
   ```

---

## Part 4: Sharing with Family Members on Your Self-Hosted Instance

Because all family members must connect to the **same Firebase project and named Firestore database ID**:
- **If using Path A (GitHub Actions):** Share the built APK from your fork with your family members. Everyone signs in with their own Google account, one member creates a Family Household in **Settings → Family Household**, and others join with the 6-character Join Code or Email Invite.
- **If using Path B (In-App Config):** Share your `google-services.json` file and Named Database ID with your family members so they can import it inside their app too.

---

## Troubleshooting

| Symptom / Error | Cause | Fix |
| :--- | :--- | :--- |
| **`ApiException: 10` / `28444` / Developer console error on Google Sign-In** | The installing APK's SHA-1 fingerprint isn't registered in your Firebase project | Open **Use Your Own Firebase** in the app, copy the live **SHA-1 Fingerprint**, add it to **Firebase Console → Project Settings → Android App**, wait 1–2 minutes, and try again. |
| **Missing `default_web_client_id` / No Web OAuth Client ID (type 3)** | `google-services.json` was downloaded before enabling Google Sign-In or adding SHA-1 | Enable **Google** under **Authentication → Sign-in method**, add your SHA-1, re-download `google-services.json`, and re-import or update `GOOGLE_SERVICES_JSON`. |
| **`Named Database Not Found` (`NOT_FOUND`)** | The Firestore database ID doesn't exist in your Firebase project yet | Create the exact named Firestore database in **Firebase Console → Firestore Database** (case-sensitive, lowercase letters/numbers/hyphens). |
| **`PERMISSION_DENIED` after signing in** | `firestore.rules` have not been deployed to your custom named database | Deploy `firestore.rules` targeting your custom database ID (see Part 2). |
| **App fails to install over an older APK (`App not installed`)** | Different signing certificate between the old APK and your self-hosted APK | Uninstall the previous build once, then install your self-hosted APK. (Export settings/rules first under **Settings → Currency & Export** if needed!) |
