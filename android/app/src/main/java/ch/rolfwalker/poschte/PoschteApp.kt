package ch.rolfwalker.poschte

import android.app.Application
import android.content.Context
import ch.rolfwalker.poschte.core.Session
import ch.rolfwalker.poschte.core.Store

class PoschteApp : Application() {
    val session by lazy { Session(this) }
    val store by lazy { Store(this, session) }
}

val Context.poschte: PoschteApp get() = applicationContext as PoschteApp
