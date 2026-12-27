package ch.rolfwalker.poschte.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import ch.rolfwalker.poschte.core.Person
import ch.rolfwalker.poschte.core.Photo
import ch.rolfwalker.poschte.core.Photos
import ch.rolfwalker.poschte.poschte
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.produceState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ch.rolfwalker.poschte.core.Catalog

/** Four tiles side by side on a phone, more on wide screens. */
val tileWidth = 76.dp
val tileGap = 6.dp

/** Long German words in narrow tiles: hyphenate and keep the two lines close. */
val tileName = TextStyle(lineHeight = 15.sp, hyphens = Hyphens.Auto, lineBreak = LineBreak.Paragraph, localeList = LocaleList("de-CH"))

/** Decoded pictures, at most 24 MiB of them: there are a few hundred. */
private val loaded = object : LruCache<String, Bitmap>(24 * 1024 * 1024) {
    override fun sizeOf(key: String, value: Bitmap) = value.allocationByteCount
}

private fun picture(context: Context, path: String): Bitmap? = loaded[path]
    ?: runCatching { context.assets.open("$path.webp").use(BitmapFactory::decodeStream) }.getOrNull()
        ?.also { loaded.put(path, it) }

private val letterColors = listOf(Brand.petrol, Color(0xFFC0476B), Color(0xFF6D4A9A), Color(0xFF2F6F9F), Color(0xFFB0413E))

/** The picture of an item, cut free so that it sits on whatever colour is behind it, or a placeholder. */
@Composable
fun ItemImage(name: String, catalogKey: String, size: Dp) {
    val context = LocalContext.current
    val image = remember(catalogKey, name) {
        val key = catalogKey.ifEmpty { Catalog.exact(name)?.image.orEmpty() }
        // Own items have no picture: the same question-mark basket for all of them.
        (if (key.isEmpty()) null else picture(context, "artikel/$key")) ?: picture(context, "artikel/unbekannt")
    }?.asImageBitmap()
    if (image != null) Image(image, null, Modifier.size(size), contentScale = ContentScale.Fit)
}

/** The chosen avatar of a person (set picture or uploaded photo), otherwise their initial. */
@Composable
fun Avatar(name: String, avatar: String, size: Dp = 36.dp) {
    val context = LocalContext.current
    val server = context.poschte.session.account.collectAsState().value?.server.orEmpty()
    val image = remember(avatar) { if (avatar.isEmpty() || Photo.isPhoto(avatar)) null else picture(context, "avatare/$avatar")?.asImageBitmap() }
    // Photos come from the cache at once, otherwise from the server; the initial shows meanwhile and on failure.
    val photo by produceState(Photos.cached(avatar), avatar, server) {
        if (Photo.isPhoto(avatar) && value == null && server.isNotEmpty()) value = Photos.load(context, server, avatar)
    }
    // produceState keeps its last value when the avatar changes: only use it for a photo avatar.
    val shown = image ?: photo?.takeIf { Photo.isPhoto(avatar) }?.asImageBitmap()
    if (shown != null) {
        Image(shown, name, Modifier.size(size).clip(CircleShape), contentScale = ContentScale.Crop)
        return
    }
    val color = letterColors[(name.hashCode() and Int.MAX_VALUE) % letterColors.size]
    Box(Modifier.size(size).clip(CircleShape).background(color), contentAlignment = Alignment.Center) {
        Text(name.take(1).uppercase(), color = Color.White, fontWeight = FontWeight.Bold, fontSize = (size.value * 0.4f).sp)
    }
}

@Composable
fun Illustration(picture: Int, modifier: Modifier = Modifier) {
    Image(painterResource(picture), null, modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp)), contentScale = ContentScale.FillWidth)
}

/** Asks for one line of text, e.g. the name of a new list. */
@Composable
fun NameDialog(title: String, initial: String = "", confirm: String = "Speichern", onDismiss: () -> Unit, onDone: (String) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { OutlinedTextField(text, { text = it.take(40) }, singleLine = true) },
        confirmButton = { TextButton(onClick = { onDone(text.trim()) }, enabled = text.isNotBlank()) { Text(confirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Abbrechen") } },
    )
}

@Composable
fun ConfirmDialog(title: String, text: String, confirm: String, onDismiss: () -> Unit, onDone: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = { TextButton(onClick = onDone) { Text(confirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Abbrechen") } },
    )
}

/** All avatars in a grid; the empty choice goes back to the initial. */
@Composable
fun AvatarDialog(name: String, selected: String, title: String = "Bild wählen", onDismiss: () -> Unit, onPick: (String) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            LazyVerticalGrid(
                GridCells.Adaptive(64.dp), Modifier.heightIn(max = 420.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(Person.avatars + "") { key ->
                    Box(
                        Modifier.aspectRatio(1f)
                            .border(3.dp, if (key == selected) MaterialTheme.colorScheme.tertiary else Color.Transparent, CircleShape)
                            .clip(CircleShape)
                            .clickable(onClickLabel = if (key.isEmpty()) "Anfangsbuchstabe" else "Dieses Bild wählen") { onPick(key) }
                            .semantics { contentDescription = if (key.isEmpty()) "Anfangsbuchstabe" else "Avatar $key" },
                        contentAlignment = Alignment.Center,
                    ) { Avatar(name, key, 56.dp) }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Abbrechen") } },
    )
}
