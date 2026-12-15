# Provisioning guide (Galaxy F70e 5G)

Installing the APK does **not** lock anything. Android only lets an app become **Device Owner** during setup or via ADB on a phone with no accounts. Until then SecureCall is an ordinary app.

Samsung-specific behaviour (Knox, One UI) and Android 17 behaviour are **unverified** by me; treat the steps below as the standard Android procedure and expect to adjust.

## Before you start
- Install and sign in to your UPI app. Test Camera. After lockdown, installs are blocked (you can use Maintenance mode later).
- Back up photos and chats. Note the phone's Google account password (Factory Reset Protection).
- Keep another phone for calls while testing.

## Method A: ADB, no factory reset
1. Phone: Settings > About phone > Software information > tap Build number 7 times. Developer options > enable USB debugging.
2. Remove **every account**: Google, Samsung, others (Settings > Accounts and backup > Manage accounts). Remove Secure Folder, Dual Messenger, work profiles, extra users. (Android refuses Device Owner otherwise.)
3. PC with [platform-tools](https://developer.android.com/tools/releasetools): connect USB, accept the debugging prompt, run:
   ```
   adb install SecureCall.apk
   adb shell dpm set-device-owner com.securecall.app/com.securecall.admin.SecureCallAdminReceiver
   ```
   Success prints `Success: Device owner set to package ...`.
4. Open SecureCall, create the 6-digit PIN, grant permissions and the default phone app role.
5. Re-add your Google account (Maintenance mode if Settings is blocked). Install anything else you need, then end maintenance.
6. Admin (lock icon) > Device policy status. Only when the app shows **CALLING-ONLY MODE ACTIVE** and every automated check is VERIFIED is lockdown applied. Then test manually (docs/TESTING.md).

Common errors: *"already several users/accounts"* = an account or user remains. *"not allowed to set the device owner"* = same cause, or a Samsung/Knox restriction; use Method B.

## Method B: QR code (needs factory reset)
1. Build the APK and host it at a direct HTTPS link (a plain file download, not a web page).
2. `python3 tools/make_provisioning_qr.py --apk SecureCall.apk --url https://.../SecureCall.apk [--ssid ... --wifi-password ...]`
3. Factory-reset the phone. On the first Welcome screen tap the same spot 6 times to reach the QR scanner (the exact gesture can vary by Samsung software version), scan `provisioning.png`.
4. SecureCall is installed as Device Owner. Continue from step 4 above.

GitHub release asset links usually redirect, which some provisioning flows reject. Host the file on a server that serves it directly if scanning fails.

## What gets applied
Lock task allowlist (SecureCall, approved apps, permission dialogs, Google Play services); lock task navigation limited to Home; no app installs/uninstalls, no unknown sources, no safe-mode boot, no new users/profiles, optional factory-reset block; SecureCall set as the persistent home screen and uninstall-blocked; user-installed apps outside the allowlist, plus Chrome/YouTube/WhatsApp/Instagram/Facebook/Play Store, hidden.

## Known limits
- Samsung system apps other than the denylist are not hidden, only blocked from launch by lock task.
- A user-installed keyboard that has a launcher icon would be hidden; approve it in the allowlist.
- The notification shade is disabled in lock mode, so missed-call notifications show only inside SecureCall.
- Android may be changed by updates; re-verify after each system update.
