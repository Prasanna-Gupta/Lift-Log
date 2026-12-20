package com.asur.gymapp.notifications

/** False when the user has turned KineZen's notifications off in system settings. */
expect fun notificationsEnabled(): Boolean

/** Opens the system screen for KineZen's notifications (permission, sound, vibration per channel). */
expect fun openNotificationSettings()
