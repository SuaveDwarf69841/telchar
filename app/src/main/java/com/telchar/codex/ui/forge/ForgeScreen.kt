package com.telchar.codex.ui.forge

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.telchar.codex.ui.components.Header
import com.telchar.codex.ui.components.ScreenBox
import com.telchar.codex.ui.theme.Forge

@Composable
fun ForgeScreen() {
    ScreenBox {
        Column {
            Header("The Forge", "Jewellery CAD", accent = Forge.Ember)
            Text(
                "The parametric ring and pendant designer arrives in a later development cycle.",
                style = MaterialTheme.typography.bodyLarge,
                color = Forge.Muted,
                modifier = Modifier.padding(20.dp),
            )
        }
    }
}
