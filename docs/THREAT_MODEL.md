# Threat model (Phase 1, v0.1)

**Asset:** a phone that behaves as calling-only; admin PIN; contacts/call history on the device.
**Primary adversary:** the owner's own future impulses / casual users (opening social apps, uninstalling, changing settings). Secondary: a thief or curious person with brief physical access.

| Threat | Mitigation | Residual risk |
|---|---|---|
| Opening blocked apps | Lock task allowlist + hiding + home replacement | Unverified on Samsung/Android 17; system apps are blocked by lock task, not hidden |
| Installing apps / unknown sources | DISALLOW_INSTALL_APPS, unknown-source restrictions | Maintenance mode intentionally lifts this for 15 min |
| Uninstalling or disabling SecureCall | Device Owner uninstall block, DISALLOW_APPS_CONTROL, uninstall restriction | Recovery-mode wipe |
| Factory reset from Settings | DISALLOW_FACTORY_RESET (optional) | Recovery menu / bootloader / hardware wipe cannot be prevented by any app |
| Safe-mode boot bypass | DISALLOW_SAFE_BOOT | None known |
| PIN guessing | PBKDF2 150k, 5 free tries then exponential lockout up to 1h, Keystore-wrapped verifier | 6-digit PIN has limited entropy; lockout is time-based (clock changes could weaken it) |
| Shoulder-surfing PIN | Dots only; 5-minute admin session | Anyone watching can see the digits |
| Data exfiltration by SecureCall | No INTERNET permission, no analytics, backups disabled, cleartext off | Other approved apps (UPI) have their own network access |
| Fingerprint misuse | Biometric admin login off by default | Any enrolled fingerprint works when enabled |
| Locked-out owner | Documented recovery (wipe + FRP) | Data loss by design |
| Emergency access blocked | No policy touches Telecom emergency routing | Must be tested manually |
| Malicious update/APK swap | Signature-checked updates by Android; permanent key recommended | Lost signing key = cannot update in place |

Out of scope: root/bootloader unlock, hardware attacks, malicious Samsung firmware, nation-state adversaries. OWASP MASVS review is **not** done; this is a design-level threat model only.
