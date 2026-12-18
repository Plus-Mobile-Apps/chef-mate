package com.plusmobileapps.chefmate.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage

/**
 * A user's profile photo in a circle. Shows [label]'s initial underneath, so it still reads as a
 * person while the photo loads, when there is none, or when it fails to load.
 */
@Composable
fun UserAvatar(url: String?, label: String, size: Dp, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier.size(size).clip(CircleShape).background(colors.tertiaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            avatarInitial(label),
            color = colors.onTertiaryContainer,
            style = TextStyle(fontSize = (size.value * 0.45f).sp),
        )
        if (!url.isNullOrBlank()) {
            AsyncImage(
                model = url,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
        }
    }
}

/** The first letter or digit of [label], upper-cased; `?` when it has none. */
fun avatarInitial(label: String): String =
    label.firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString() ?: "?"
