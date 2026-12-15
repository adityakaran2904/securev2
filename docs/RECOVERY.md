# Recovery, deactivation and uninstalling

## Normal removal (you know the PIN)
Lock icon > PIN > **Recovery and deactivation** > re-enter PIN > Deactivate. This removes every restriction, un-hides apps, drops Device Owner and restores the normal launcher. You can then uninstall SecureCall from Settings like any app.

## Maintenance (install an app, change a setting)
Lock icon > PIN > Maintenance mode > Start (15 min). Lock mode, install block and Play Store hiding are lifted; Settings and Play Store buttons appear. It ends automatically; return to SecureCall to complete re-locking.

## Forgot the PIN
There is **no backdoor, reset code or hidden bypass**, by design. The only way out is to erase the phone:
1. Power off. Boot into Android Recovery (on most Samsung phones: connect USB to a PC or hold the recovery key combination for your model, typically Volume Up + Power). Check Samsung's instructions for the F70e.
2. Choose **Wipe data / factory reset**.
3. After the reset you must sign in with the **Google account that was on the phone** (Factory Reset Protection). Keep that password safe.

This means anyone with physical access can still erase the phone. SecureCall cannot, and does not claim to, prevent recovery-mode wipes, bootloader actions or hardware attacks. It does make casual uninstalling or disabling impossible without the PIN, and the optional factory-reset block removes the Settings route.

## If SecureCall misbehaves and you cannot open admin
- ADB (if USB debugging is still on): `adb shell dpm remove-active-admin com.securecall.app/com.securecall.admin.SecureCallAdminReceiver` works only for test-only builds, so do not count on it for this release build.
- Otherwise use the factory-reset route above.
SecureCall leaves USB debugging available (it does not set the debugging restriction) so you can inspect logs with `adb logcat` while testing.

## Emergency calls
Never blocked by SecureCall's policies. The Emergency screen and the Dialer both place 112 through Android's Telecom service. Test it (see TESTING.md).
