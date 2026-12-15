# Test plan

Nothing here has been run yet. Run all of it on the real phone, ideally with a spare SIM/phone first.

## Before provisioning (safe)
- [ ] CI build succeeds; APK installs; app opens (Welcome screen).
- [ ] No INTERNET permission: `aapt dump permissions app-release.apk`.

## After provisioning
| # | Test | Expected |
|---|------|----------|
| 1 | `adb shell dpm list-owners` | SecureCall listed as device owner |
| 2 | Admin > Device policy status | all automated checks VERIFIED; banner CALLING-ONLY MODE ACTIVE |
| 3 | Press Home from anywhere | returns to SecureCall |
| 4 | Look for Chrome, YouTube, WhatsApp, Instagram, Play Store | not visible / cannot launch |
| 5 | Try installing an APK / Play install | blocked |
| 6 | Settings > Apps > SecureCall | cannot uninstall/disable/force stop |
| 7 | Outgoing call to a contact | rings, shows in-call UI with timer, End works |
| 8 | Incoming call (screen on and screen off/locked) | in-call UI appears, Answer/Decline work, ringtone plays |
| 9 | Missed call | badge appears on Recents |
| 10 | **Emergency**: dial 112 only if your carrier allows a test, otherwise verify the number reaches the network's emergency handling; never rely on an untested path | connects |
| 11 | Launch Camera and UPI app from dashboard; scan a QR; make a small UPI payment | works; Home returns to SecureCall |
| 12 | UPI app permission prompts (camera, contacts) | dialogs appear and work |
| 13 | Reboot | lands on SecureCall, policy still VERIFIED |
| 14 | Force a crash / swipe away SecureCall | relaunches as home, lock re-applied |
| 15 | Wrong PIN 5 times | lockout with growing delay |
| 16 | Maintenance mode | Settings and Play Store open; auto-ends; lock restored |
| 17 | Deactivate | normal phone restored; app uninstallable |
| 18 | Airplane mode / no network | calls UI unaffected (offline app) |
| 19 | Battery saver, long idle | incoming call still rings |
| 20 | After a system update | re-run 2 and 7-13 |

## Known unknowns to watch
Samsung/Knox interference with Device Owner, Android 17 changes, whether Samsung's own in-call UI still appears, UPI app behaviour inside lock task, notification full-screen intent on the lock screen.
