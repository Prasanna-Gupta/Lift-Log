package com.asur.gymapp.notifications

import com.asur.gymapp.core.appContext

import android.content.Intent
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat

actual fun notificationsEnabled(): Boolean =
    NotificationManagerCompat.from(appContext).areNotificationsEnabled()

actual fun openNotificationSettings() {
    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, appContext.packageName)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    appContext.startActivity(intent)
}
