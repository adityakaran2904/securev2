package com.securecall.ui

enum class Screen(val isAdmin: Boolean = false) {
    WELCOME, PROVISION, PIN_SETUP, PERMISSIONS,
    DASHBOARD, URGE, DIALER, CONTACTS, RECENTS, EMERGENCY,
    ADMIN_AUTH,
    ADMIN_HOME(true), ADMIN_POLICY(true), ADMIN_APPS(true), ADMIN_PRIVACY(true),
    ADMIN_EVENTS(true), ADMIN_MAINTENANCE(true), ADMIN_SETTINGS(true), ADMIN_DEACTIVATE(true)
}
