package ch.rolfwalker.poschte.core

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

data class Account(val server: String, val token: String, val userId: String)

/** Login of this device. Not part of any backup (allowBackup=false). */
class Session(context: Context) {
    private val prefs = context.getSharedPreferences("session", Context.MODE_PRIVATE)
    private val state = MutableStateFlow(load())
    val account = state.asStateFlow()

    private fun load(): Account? {
        val token = prefs.getString("token", null) ?: return null
        return Account(prefs.getString("server", "")!!, token, prefs.getString("userId", "")!!)
    }

    fun save(account: Account) {
        prefs.edit().putString("server", account.server).putString("token", account.token)
            .putString("userId", account.userId).apply()
        state.value = account
    }

    fun clear() {
        prefs.edit().clear().apply()
        state.value = null
    }
}
