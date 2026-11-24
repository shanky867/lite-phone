package com.litephone.app.tools

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.litephone.app.LitePhoneApplication
import com.litephone.app.data.MarkdownNote
import com.litephone.app.ui.LitePhoneUiState
import com.litephone.app.ui.screens.NotesAndScratchpadToolPane
import com.litephone.app.ui.theme.LitePhoneTheme

class NotesActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as LitePhoneApplication).container
        setContent {
            val scope = androidx.compose.runtime.rememberCoroutineScope()
            LaunchedEffect(Unit) { container.markdownNotesRepository.refresh() }
            val focusState by container.focusRepository.state.collectAsStateWithLifecycle()
            val notes by container.markdownNotesRepository.notes.collectAsStateWithLifecycle()
            val uiState = LitePhoneUiState(
                persisted = focusState,
                markdownNotes = notes,
            )
            LitePhoneTheme(
                themeMode = focusState.themeMode,
                useDynamicColor = focusState.useDynamicColor,
                fontStyle = focusState.fontStyle,
                fontScale = focusState.fontScale,
                fontWeightOffset = focusState.fontWeightOffset,
            ) {
                NotesScaffold(
                    uiState = uiState,
                    onSaveNote = { fileName, content ->
                        scope.launch { container.markdownNotesRepository.saveNote(fileName, content) }
                    },
                    onDeleteNote = { fileName ->
                        scope.launch { container.markdownNotesRepository.deleteNote(fileName) }
                    },
                    onUpdateScratchpad = { text ->
                        scope.launch { container.focusRepository.updateScratchpad(text) }
                    },
                    onBack = { finish() },
                )
            }
        }
    }

}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NotesScaffold(
    uiState: LitePhoneUiState,
    onSaveNote: (String?, String) -> Unit,
    onDeleteNote: (String) -> Unit,
    onUpdateScratchpad: (String) -> Unit,
    onBack: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Notes") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        androidx.compose.foundation.layout.Box(
            modifier = Modifier.padding(padding),
        ) {
            NotesAndScratchpadToolPane(
                uiState = uiState,
                onSaveNote = onSaveNote,
                onDeleteNote = onDeleteNote,
                onUpdateScratchpad = onUpdateScratchpad,
            )
        }
    }
}
