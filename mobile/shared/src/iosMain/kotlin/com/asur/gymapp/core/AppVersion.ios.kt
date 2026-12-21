package com.asur.gymapp.core

import platform.Foundation.NSBundle
import platform.Foundation.NSUserDefaults

actual fun appVersionName(): String =
    NSBundle.mainBundle.objectForInfoDictionaryKey("CFBundleShortVersionString") as? String ?: "0.0.0"

actual object LocalPrefs {
    actual fun getString(key: String): String? = NSUserDefaults.standardUserDefaults.stringForKey(key)

    actual fun putString(key: String, value: String) {
        NSUserDefaults.standardUserDefaults.setObject(value, forKey = key)
    }
}
