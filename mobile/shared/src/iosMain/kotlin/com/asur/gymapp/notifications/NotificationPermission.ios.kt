package com.asur.gymapp.notifications

// iOS pushes are not wired up yet (no APNs setup), so there is nothing to check or open.
actual fun notificationsEnabled(): Boolean = true

actual fun openNotificationSettings() {}
