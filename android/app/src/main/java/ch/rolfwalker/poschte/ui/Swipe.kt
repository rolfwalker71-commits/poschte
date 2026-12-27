package ch.rolfwalker.poschte.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val boughtGreen = Color(0xFF2E7D32)
private val deleteRed = Color(0xFFC62828)

/**
 * Swipe right = bought, swipe left = delete. The coloured action shows behind the content while it is dragged;
 * [labels] adds the words (rows have room for them, narrow tiles only show the icon).
 */
@Composable
fun SwipeActions(
    shape: Shape,
    onBought: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    labels: Boolean = true,
    content: @Composable () -> Unit,
) {
    val state = rememberSwipeToDismissBoxState(
        confirmValueChange = { target ->
            when (target) {
                SwipeToDismissBoxValue.StartToEnd -> { onBought(); true }
                SwipeToDismissBoxValue.EndToStart -> { onDelete(); true }
                SwipeToDismissBoxValue.Settled -> false
            }
        },
    )
    // If the item is still here a moment after it was swiped away (the action was undone at once), the row comes back.
    LaunchedEffect(state.currentValue) {
        if (state.currentValue != SwipeToDismissBoxValue.Settled) {
            delay(700)
            state.snapTo(SwipeToDismissBoxValue.Settled)
        }
    }
    SwipeToDismissBox(
        state = state, modifier = modifier,
        backgroundContent = {
            val direction = state.dismissDirection
            if (direction == SwipeToDismissBoxValue.Settled) return@SwipeToDismissBox
            val bought = direction == SwipeToDismissBoxValue.StartToEnd
            Row(
                Modifier.fillMaxSize().clip(shape).background(if (bought) boughtGreen else deleteRed).padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (bought) Arrangement.Start else Arrangement.End,
            ) {
                Icon(if (bought) Icons.Filled.Check else Icons.Filled.Delete, null, tint = Color.White)
                if (labels) Text(if (bought) " Gekauft" else " Löschen", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            }
        },
        content = { Box { content() } },
    )
}
