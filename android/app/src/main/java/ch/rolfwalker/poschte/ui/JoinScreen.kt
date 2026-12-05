package ch.rolfwalker.poschte.ui

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ch.rolfwalker.poschte.BuildConfig
import ch.rolfwalker.poschte.R
import ch.rolfwalker.poschte.core.Account
import ch.rolfwalker.poschte.core.Api
import ch.rolfwalker.poschte.core.JoinLink
import ch.rolfwalker.poschte.poschte
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.put

@Serializable private data class Preview(val type: String, val groupName: String? = null)
@Serializable private data class Joined(val userId: String, val token: String? = null)

/** Takes an invitation by QR code or link. Also used when already signed in, to join a further group. */
@Composable
fun JoinScreen(incoming: String?, onConsumed: () -> Unit, onCancel: (() -> Unit)?, onJoined: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val account by context.poschte.session.account.collectAsState()
    var text by rememberSaveable { mutableStateOf("") }
    var pending by remember { mutableStateOf<Pair<JoinLink, Preview>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val notice by context.poschte.store.message.collectAsState()

    fun offer(value: String) {
        val link = JoinLink.parse(value, allowHttp = BuildConfig.DEBUG)
        if (link == null) {
            error = "Das ist keine gültige Poschte!-Einladung."
            return
        }
        val current = account
        if (current != null && current.server != link.server) {
            error = "Diese Einladung gehört zu einem anderen Server (${link.host})."
            return
        }
        busy = true
        error = null
        scope.launch {
            runCatching {
                Api.json.decodeFromString<Preview>(
                    Api.call(link.server, null, "POST", "/api/invites/preview") { put("code", link.code) },
                )
            }
                .onSuccess {
                    if (current != null && it.type != "group") error = "Du bist schon angemeldet."
                    else pending = link to it
                }
                .onFailure { error = it.localizedMessage }
            busy = false
        }
    }

    LaunchedEffect(incoming) {
        if (incoming != null) {
            offer(incoming)
            onConsumed()
        }
    }

    Column(Modifier.fillMaxSize()) {
    Header()
    Column(
        Modifier.weight(1f).belowHeader().verticalScroll(rememberScrollState())
            .wrapContentSize(Alignment.TopCenter).widthIn(max = 480.dp).padding(horizontal = 24.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Illustration(R.drawable.art_qr)
        Text("Einladung scannen", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
        Text("Den QR-Code erstellt jemand aus der Gruppe. Er gilt einmal und läuft nach 24 Stunden ab.")
        Button(
            onClick = {
                val options = GmsBarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build()
                GmsBarcodeScanning.getClient(context, options).startScan()
                    .addOnSuccessListener { offer(it.rawValue.orEmpty()) }
                    .addOnFailureListener { error = "Scanner nicht verfügbar: ${it.localizedMessage}" }
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("QR-Code scannen") }
        OutlinedTextField(text, { text = it }, Modifier.fillMaxWidth(), label = { Text("oder Einladungslink einfügen") }, maxLines = 3)
        OutlinedButton(onClick = { offer(text) }, enabled = text.isNotBlank() && !busy, modifier = Modifier.fillMaxWidth()) {
            Text("Link verwenden")
        }
        if (onCancel != null) TextButton(onClick = onCancel) { Text("Abbrechen") }
        if (busy) CircularProgressIndicator()
        (error ?: notice)?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
    }

    pending?.let { (link, preview) ->
        var name by remember { mutableStateOf("") }
        var groupName by remember { mutableStateOf("Familie") }
        val needsName = account == null && preview.type != "device"
        AlertDialog(
            onDismissRequest = { pending = null },
            title = {
                Text(
                    when (preview.type) {
                        "group" -> "Gruppe «${preview.groupName}» beitreten"
                        "device" -> "Dieses Gerät anmelden"
                        else -> "Neuer Haushalt"
                    },
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Server: ${link.host}")
                    if (needsName) OutlinedTextField(name, { name = it.take(40) }, label = { Text("Dein Name") }, singleLine = true)
                    if (preview.type == "new") {
                        OutlinedTextField(groupName, { groupName = it.take(40) }, label = { Text("Name der Gruppe") }, singleLine = true)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !needsName || name.isNotBlank(),
                    onClick = {
                        pending = null
                        busy = true
                        scope.launch {
                            runCatching {
                                Api.json.decodeFromString<Joined>(
                                    Api.call(link.server, account?.token, "POST", "/api/invites/redeem") {
                                        put("code", link.code)
                                        put("name", name.trim())
                                        put("groupName", groupName.trim())
                                        put("deviceName", "${Build.MANUFACTURER} ${Build.MODEL}".take(60))
                                    },
                                )
                            }
                                .onSuccess {
                                    context.poschte.store.message.value = null
                                    if (it.token != null) context.poschte.session.save(Account(link.server, it.token, it.userId))
                                    // For a person already signed in the new group arrives with the next sync.
                                    runCatching { context.poschte.store.refresh() }
                                    context.poschte.store.start()
                                    onJoined()
                                }
                                .onFailure { error = it.localizedMessage }
                            busy = false
                        }
                    },
                ) { Text("Beitreten") }
            },
            dismissButton = { TextButton(onClick = { pending = null }) { Text("Abbrechen") } },
        )
    }
}
