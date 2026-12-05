package ch.rolfwalker.poschte

import android.app.Application
import android.content.Context
import ch.rolfwalker.poschte.core.Session
import ch.rolfwalker.poschte.core.Store
import ch.rolfwalker.poschte.push.Push
import ch.rolfwalker.poschte.widget.Widgets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

class PoschteApp : Application() {
    val session by lazy { Session(this) }
    val store by lazy { Store(this, session, onLogout = { Push.clear(this) }) }
    /** For work that must outlive a screen. */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @OptIn(FlowPreview::class)
    override fun onCreate() {
        super.onCreate()
        Push.init(this)
        // Whatever changes the lists, the widgets on the home screen follow.
        scope.launch {
            store.cache.drop(1).debounce(300).collect { Widgets.redraw(this@PoschteApp) }
        }
    }
}

val Context.poschte: PoschteApp get() = applicationContext as PoschteApp
