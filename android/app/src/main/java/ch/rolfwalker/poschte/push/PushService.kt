package ch.rolfwalker.poschte.push

import ch.rolfwalker.poschte.poschte
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.launch

class PushService : FirebaseMessagingService() {
    override fun onMessageReceived(message: RemoteMessage) {
        if (poschte.session.account.value == null) return
        Notices.show(this, message.data)
        // The lists and widgets should show what the notification talks about.
        poschte.scope.launch { poschte.store.sync() }
    }

    override fun onNewToken(token: String) {
        poschte.scope.launch { Push.sync(this@PushService) }
    }
}
