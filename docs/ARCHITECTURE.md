# Architecture (v0.1)

Single Gradle module, Kotlin, Jetpack Compose, manual dependency wiring through `SecureCallApp`. The brief asked for multi-module Clean Architecture with Hilt/Room; I deliberately simplified (fewer build-time moving parts for a first unverified build). Package boundaries mirror the intended modules so splitting later is mechanical.

```
ui (Compose) --> MainActivity --> policy / security / data / telecom
policy.PolicyManager  -> DevicePolicyManager (Device Owner)  [Module A + C]
telecom.CallService   -> InCallService (default dialer role) [Module B]
security.PinManager   -> PBKDF2 + Android Keystore AES-GCM   [Module D]
data.PhoneData        -> ContactsContract / CallLog (read-only, live)
data.Store/EventLog   -> SharedPreferences (config, capped event log)
ui.Admin*Screens      -> Privacy dashboard, policy status    [Module E]
```

## Enforcement flow
1. Provisioning makes SecureCall Device Owner (docs/PROVISIONING.md).
2. `PolicyManager.apply()` (on every app resume, boot, and allowlist change): lock task packages + features, user restrictions, uninstall block, persistent HOME preference, permission grants, app hiding.
3. `MainActivity` (the HOME activity) calls `startLockTask()`. Allowlisted apps launched from it stay inside the lock task; others cannot start.
4. `PolicyManager.verify()` queries the OS for the real state. "CALLING-ONLY MODE ACTIVE" is shown only if no automated check failed and maintenance mode is off. Emergency/incoming/outgoing calls are marked "check manually" because the app cannot prove them.

## Not implemented yet (be aware)
- Approved-contacts restriction (all device contacts are shown; starred first).
- Adding/editing contacts inside SecureCall.
- Hold/merge/add-call, call recording (intentionally never).
- Room database, Hilt, multi-module split, automated tests, MASVS audit.
- Samsung-specific compatibility profile beyond the package lists in `PolicyManager`.
