package com.asur.gymapp.notifications

/** Points this phone's push token at the signed-in account. Called after every sign-in and app start. */
expect suspend fun registerFcmToken()

/**
 * Stops this phone getting the signed-in account's pushes. Called just before
 * signing out, while the session can still delete its own row. Best effort:
 * offline, sign-out still goes ahead, and the next account's sign-in moves
 * the token over anyway.
 */
expect suspend fun unregisterFcmToken()
