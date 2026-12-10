package com.moltrax.personalnoteapp.ui.components

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.moltrax.personalnoteapp.ui.theme.dhPress

@Composable
internal fun DhCreateAction(label: String, onClick: () -> Unit, expanded: Boolean = true) {
    val interaction = remember { MutableInteractionSource() }
    ExtendedFloatingActionButton(
        onClick = onClick,
        modifier = Modifier.dhPress(interaction).semantics { contentDescription = label },
        expanded = expanded,
        icon = { Icon(Icons.Default.Add, contentDescription = null) },
        text = { Text(label, Modifier.clearAndSetSemantics {}) },
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        interactionSource = interaction,
    )
}
