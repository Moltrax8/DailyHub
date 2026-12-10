package com.moltrax.personalnoteapp.ui.screen.notes

import com.moltrax.personalnoteapp.ui.components.DhCreateAction
import com.moltrax.personalnoteapp.ui.components.DhLoadingState
import com.moltrax.personalnoteapp.ui.theme.dhRowEntrance
import androidx.compose.foundation.lazy.itemsIndexed

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.moltrax.personalnoteapp.R
import com.moltrax.personalnoteapp.domain.model.Note
import com.moltrax.personalnoteapp.ui.components.DhCard
import com.moltrax.personalnoteapp.ui.components.DhEmptyState
import com.moltrax.personalnoteapp.ui.components.DhSearchField
import com.moltrax.personalnoteapp.ui.components.DhTopBar
import com.moltrax.personalnoteapp.ui.navigation.NoteDetail
import java.text.SimpleDateFormat
import java.util.Date

@Composable
fun NotesScreen(
    nav: NavController,
    vm: NotesViewModel = hiltViewModel(),
) {
    val state by vm.state.collectAsStateWithLifecycle()

    Scaffold(
        topBar = { DhTopBar(title = stringResource(R.string.notes_title)) },
        floatingActionButton = {
            DhCreateAction(stringResource(R.string.note_new), onClick = { nav.navigate(NoteDetail("new")) })
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            DhSearchField(
                value = state.query,
                onValueChange = vm::setQuery,
                onClear = { vm.setQuery("") },
                placeholder = stringResource(R.string.notes_search_hint),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
            if (!state.loaded) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    DhLoadingState(message = stringResource(R.string.loading))
                }
            } else if (state.notes.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    DhEmptyState(
                        icon = Icons.Default.Description,
                        title = stringResource(if (state.query.isBlank()) R.string.notes_empty_title else R.string.notes_no_results),
                        description = if (state.query.isBlank()) stringResource(R.string.notes_empty_desc) else "",
                        actionLabel = if (state.query.isNotBlank()) stringResource(R.string.common_clear) else null,
                        onAction = { vm.setQuery("") },
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    itemsIndexed(state.notes, key = { _, note -> note.id }) { index, note ->
                        NoteCard(note = note, onClick = { nav.navigate(NoteDetail(note.id)) }, modifier = Modifier.dhRowEntrance(index))
                    }
                }
            }
        }
    }
}

@Composable
private fun NoteCard(note: Note, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val locale = LocalConfiguration.current.locales[0]
    val dateText = SimpleDateFormat("d MMM yyyy, HH:mm", locale).format(Date(note.updatedAt))
    DhCard(modifier = modifier, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                note.title.ifBlank { stringResource(R.string.note_untitled) },
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (note.isPinned) {
                Icon(
                    Icons.Default.PushPin,
                    contentDescription = stringResource(R.string.note_pinned),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
        if (note.body.isNotBlank()) {
            Text(
                note.body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            dateText,
            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
