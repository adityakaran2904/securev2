#!/usr/bin/env python3
"""Build the Android Enterprise QR-provisioning payload for SecureCall.

Usage:
  python3 make_provisioning_qr.py --apk SecureCall-release.apk --url https://example.com/SecureCall.apk
Optional Wi-Fi so the phone can download the APK during setup:
  --ssid MyWifi --wifi-password secret --wifi-security WPA

The APK must be reachable at --url by a plain HTTPS GET (no login, no redirect to a web page).
Writes provisioning.json, and provisioning.png if the optional 'qrcode' package is installed
(pip install qrcode[pil]). Otherwise paste provisioning.json into any QR generator.
"""
import argparse, base64, hashlib, json, sys

COMPONENT = "com.securecall.app/com.securecall.admin.SecureCallAdminReceiver"

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--apk", required=True)
    ap.add_argument("--url", required=True)
    ap.add_argument("--ssid")
    ap.add_argument("--wifi-password")
    ap.add_argument("--wifi-security", default="WPA", choices=["WPA", "WEP", "NONE"])
    a = ap.parse_args()

    if not a.url.startswith("https://"):
        sys.exit("The APK URL must be https://")

    with open(a.apk, "rb") as f:
        digest = hashlib.sha256(f.read()).digest()
    checksum = base64.urlsafe_b64encode(digest).decode().rstrip("=")

    payload = {
        "android.app.extra.PROVISIONING_DEVICE_ADMIN_COMPONENT_NAME": COMPONENT,
        "android.app.extra.PROVISIONING_DEVICE_ADMIN_PACKAGE_DOWNLOAD_LOCATION": a.url,
        "android.app.extra.PROVISIONING_DEVICE_ADMIN_PACKAGE_CHECKSUM": checksum,
        "android.app.extra.PROVISIONING_LEAVE_ALL_SYSTEM_APPS_ENABLED": True,
    }
    if a.ssid:
        payload["android.app.extra.PROVISIONING_WIFI_SSID"] = a.ssid
        payload["android.app.extra.PROVISIONING_WIFI_SECURITY_TYPE"] = a.wifi_security
        if a.wifi_password:
            payload["android.app.extra.PROVISIONING_WIFI_PASSWORD"] = a.wifi_password

    text = json.dumps(payload, separators=(",", ":"))
    with open("provisioning.json", "w") as f:
        f.write(text)
    print(text)

    try:
        import qrcode
        qrcode.make(text).save("provisioning.png")
        print("\nWrote provisioning.png - scan it on the phone's first Welcome screen.")
    except ImportError:
        print("\nWrote provisioning.json. Install 'qrcode[pil]' or use any QR generator to encode it.")

if __name__ == "__main__":
    main()
