# SecureCall

Turns an Android phone into a dedicated calling device (calls, contacts, emergency, plus apps you approve such as Camera and a UPI app) using **Android Device Owner + Lock Task Mode**. No root, no accessibility tricks, no overlays.

> **Status: v0.1, written but not yet compiled or tested on a real device.** Expect to fix build errors and device quirks. Read `docs/TESTING.md` before relying on it, and keep a second phone handy.

## 1. Get the APK (no Android Studio needed)

1. Create a **private** repository on github.com.
2. Upload this whole folder to it (including the hidden `.github` folder). Easiest is git:
   ```
   git init && git add . && git commit -m "SecureCall"
   git branch -M main
   git remote add origin https://github.com/<you>/<repo>.git
   git push -u origin main
   ```
3. Open the repo's **Actions** tab. The *Build SecureCall APK* workflow runs on push (or press **Run workflow**).
4. When it turns green, open the run and download the **SecureCall-apk** artifact (a zip containing `app-release.apk`).
5. If it fails red, open the failed step and send me the error text. That is the normal next step for a first build.

### Permanent signing key (recommended)
Without it every build is signed with a new throw-away key, so you could not update an installed copy in place.
```
keytool -genkeypair -keystore release.jks -alias securecall -keyalg RSA -keysize 4096 -validity 10000
base64 -w0 release.jks     # copy the output
```
Add repository secrets (Settings > Secrets and variables > Actions): `KEYSTORE_BASE64` (that output), `KEYSTORE_PASSWORD` (use the same password for store and key), `KEY_ALIAS` (`securecall`). Keep `release.jks` safe and out of the repo.

## 2. Prepare the phone

1. Install your **UPI app** and sign in. Test Camera and calls.
2. Back up photos/data. Note your Google account (needed after any factory reset).
3. Install the APK (allow "install unknown apps" for your browser/files app once).
4. Open SecureCall and follow **Provisioning guide**.

Full details: `docs/PROVISIONING.md`. Recovery and uninstall: `docs/RECOVERY.md`.

## Layout
- `app/src/main/java/com/securecall/policy` - Device Owner policy engine (lock task, restrictions, hiding, verification)
- `.../telecom` - InCallService + in-call UI (default dialer)
- `.../security` - PIN (PBKDF2 + Keystore AES-GCM), rate limiting, admin session
- `.../ui` - Jetpack Compose screens
- `docs/` - architecture, threat model, provisioning, recovery, testing, privacy
- `tools/make_provisioning_qr.py` - QR payload for the factory-reset provisioning method

## Recovery mode (v0.2)
- Adult-content DNS filter (CleanBrowsing Adult Filter) enforced system-wide via Private DNS; VPN setup and network reset blocked so it cannot be bypassed. Needs internet the first time you open the app after provisioning.
- Instagram, YouTube, Facebook, Reddit, Snapchat, ShareChat/Moj, all common browsers etc. are hidden and cannot be re-installed (installs blocked).
- Maintenance mode and deactivation need a 24-hour wait after you request them.
- Dashboard shows your clean-day streak; the "urge" screen runs a 10-minute breathing/delay timer.
- Strongly recommended: let a trusted person (friend/family) set the admin PIN, so you do not know it.
