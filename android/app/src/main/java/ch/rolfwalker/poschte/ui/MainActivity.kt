package ch.rolfwalker.poschte.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ch.rolfwalker.poschte.poschte

private enum class Page { LIST, ADD, GROUP, SETTINGS, JOIN }

class MainActivity : ComponentActivity() {
    private val link = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) link.value = intent?.dataString
        val prefs = getSharedPreferences("settings", Context.MODE_PRIVATE)
        setContent {
            PoschteTheme {
                Surface(Modifier.fillMaxSize()) {
                    val account by poschte.session.account.collectAsState()
                    var onboarded by remember { mutableStateOf(prefs.getBoolean("onboarded", false)) }
                    var page by rememberSaveable { mutableStateOf(Page.LIST) }
                    var listId by remember { mutableStateOf(prefs.getString("list", null)) }
                    val select: (String) -> Unit = {
                        listId = it
                        prefs.edit().putString("list", it).apply()
                    }
                    fun done() {
                        prefs.edit().putBoolean("onboarded", true).apply()
                        onboarded = true
                    }
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                        Box(Modifier.widthIn(max = 640.dp)) {
                            when {
                                account == null && !onboarded && link.value == null -> Onboarding(::done)
                                account == null -> {
                                    page = Page.LIST
                                    JoinScreen(link.value, { done(); link.value = null }, null, ::done)
                                }
                                // An opened invitation while signed in: join a further group.
                                link.value != null || page == Page.JOIN -> {
                                    BackHandler { page = Page.GROUP; link.value = null }
                                    page = Page.JOIN
                                    JoinScreen(link.value, { link.value = null }, { page = Page.GROUP }) { page = Page.LIST }
                                }
                                page == Page.ADD -> {
                                    BackHandler { page = Page.LIST }
                                    AddScreen(listId) { page = Page.LIST }
                                }
                                page == Page.GROUP -> {
                                    BackHandler { page = Page.LIST }
                                    GroupScreen(listId, select, onJoin = { page = Page.JOIN }) { page = Page.LIST }
                                }
                                page == Page.SETTINGS -> {
                                    BackHandler { page = Page.LIST }
                                    SettingsScreen { page = Page.LIST }
                                }
                                else -> ListScreen(
                                    listId, select,
                                    onAdd = { page = Page.ADD },
                                    onGroup = { page = Page.GROUP },
                                    onSettings = { page = Page.SETTINGS },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        poschte.store.start()
    }

    override fun onStop() {
        poschte.store.stop()
        super.onStop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        link.value = intent.dataString
    }
}
