package com.example.model

/**
 * What the app follows for its colour scheme.
 *
 * SYSTEM is the device's own setting, which is why it cannot be resolved to a
 * boolean here: only the platform knows what the device is set to right now.
 */
enum class ThemeMode(val storedValue: String, val label: String) {
    SYSTEM("system", "System"),
    DARK("dark", "Dark"),
    LIGHT("light", "Light");

    companion object {
        /** An unknown or absent stored value falls back to Dark, the app's own palette. */
        fun fromStored(value: String?): ThemeMode =
            entries.firstOrNull { it.storedValue.equals(value, ignoreCase = true) } ?: DARK
    }
}
