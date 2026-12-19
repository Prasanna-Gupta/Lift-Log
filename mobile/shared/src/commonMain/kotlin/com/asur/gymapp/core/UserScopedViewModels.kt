package com.asur.gymapp.core

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel

/**
 * Owns one ViewModelStore per signed-in user.
 *
 * The screens' ViewModels would otherwise live in the activity's store, which
 * outlives a sign-out. Signing out and back in as someone else in the same
 * session would then show the previous person's diet log, photos and
 * profile until each screen happened to reload.
 *
 * This holder itself lives in the activity's store, so the per-user stores
 * still survive rotation, which a store created in composition would not.
 */
class UserScopedStores : ViewModel() {
    private val stores = mutableMapOf<String, ViewModelStore>()

    fun storeFor(userId: String): ViewModelStore {
        // Only one user is ever signed in: drop anyone else's ViewModels.
        stores.keys.filter { it != userId }.forEach { stores.remove(it)?.clear() }
        return stores.getOrPut(userId) { ViewModelStore() }
    }

    fun clearAll() {
        stores.values.forEach { it.clear() }
        stores.clear()
    }

    override fun onCleared() = clearAll()
}

/** Gives [content]'s `viewModel { }` calls a store that belongs to [userId]. */
@Composable
fun UserScopedViewModels(userId: String, holder: UserScopedStores, content: @Composable () -> Unit) {
    val owner = remember(userId) {
        val store = holder.storeFor(userId)
        object : ViewModelStoreOwner {
            override val viewModelStore: ViewModelStore = store
        }
    }
    CompositionLocalProvider(LocalViewModelStoreOwner provides owner, content = content)
}

@Composable
fun rememberUserScopedStores(): UserScopedStores = viewModel { UserScopedStores() }
