package ch.rolfwalker.poschte.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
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

/** Long German words in narrow tiles: hyphenate and keep the two lines close. */
val tileName = TextStyle(lineHeight = 17.sp, hyphens = Hyphens.Auto, lineBreak = LineBreak.Paragraph, localeList = LocaleList("de-CH"))

private val loaded = HashMap<String, Bitmap?>()

private fun picture(context: Context, key: String): Bitmap? = loaded.getOrPut(key) {
    runCatching { context.assets.open("artikel/$key.png").use(BitmapFactory::decodeStream) }.getOrNull()
}

private val letterColors = listOf(Brand.leaf, Brand.carrot, Color(0xFF6D4A9A), Color(0xFF2F6F9F), Color(0xFFB0413E))

/** The picture of an item on a white card, or its first letter in a colour per category. */
@Composable
fun ItemImage(name: String, catalogKey: String, category: String, size: Dp) {
    val context = LocalContext.current
    val image = remember(catalogKey, name) {
        val key = catalogKey.ifEmpty { Catalog.exact(name)?.image.orEmpty() }
        if (key.isEmpty()) null else picture(context, key)?.asImageBitmap()
    }
    if (image != null) {
        Image(image, null, Modifier.size(size).clip(RoundedCornerShape(14.dp)).background(Color.White))
    } else {
        val color = letterColors[Catalog.categories.indexOf(category).coerceAtLeast(0) % letterColors.size]
        Box(Modifier.size(size).clip(RoundedCornerShape(14.dp)).background(color), contentAlignment = Alignment.Center) {
            Text(name.take(1).uppercase(), color = Color.White, fontSize = (size.value * 0.42f).sp, fontWeight = FontWeight.ExtraBold)
        }
    }
}

@Composable
fun Avatar(name: String, size: Dp = 36.dp) {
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
