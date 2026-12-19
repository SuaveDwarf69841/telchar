package com.telchar.codex.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.telchar.codex.ui.theme.Forge

@Composable
fun Header(
    title: String,
    eyebrow: String,
    accent: Color = Forge.Mithril,
    onBack: (() -> Unit)? = null,
    actions: @Composable () -> Unit = {},
) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Forge.Deep, Forge.Void.copy(alpha = 0.0f))))
            .statusBarsPadding()
            .padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) {
                // the back button sits in a small tinted hex, so it reads as a control at a glance
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.background(accent.copy(alpha = 0.12f), androidx.compose.foundation.shape.GenericShape { sz, _ ->
                        moveTo(sz.width * .25f, sz.height * .04f); lineTo(sz.width * .75f, sz.height * .04f); lineTo(sz.width * .98f, sz.height / 2)
                        lineTo(sz.width * .75f, sz.height * .96f); lineTo(sz.width * .25f, sz.height * .96f); lineTo(sz.width * .02f, sz.height / 2); close()
                    }),
                ) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = accent)
                }
                Spacer(Modifier.width(6.dp))
            } else {
                Spacer(Modifier.width(12.dp))
            }
            Column(Modifier.weight(1f)) {
                Eyebrow(eyebrow, color = accent)
                Spacer(Modifier.height(2.dp))
                Text(
                    title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = Forge.Text,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    // marked as a heading so TalkBack users can jump between page titles
                    modifier = Modifier.semantics { heading() },
                )
            }
            actions()
        }
        // a hairline in the page's colour that fades out at both ends
        Spacer(Modifier.height(6.dp))
        androidx.compose.foundation.layout.Box(
            Modifier.fillMaxWidth().height(1.dp)
                .background(Brush.horizontalGradient(listOf(Color.Transparent, accent.copy(alpha = 0.7f), Color.Transparent))),
        )
    }
}
