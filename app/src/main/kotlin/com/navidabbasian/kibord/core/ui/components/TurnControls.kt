package com.navidabbasian.kibord.core.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.navidabbasian.kibord.core.ui.theme.kiShape

@Composable
internal fun TurnExitButton(modifier: Modifier = Modifier, onClick: () -> Unit) {
    FilledTonalIconButton(onClick = onClick, modifier = modifier) {
        Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = "خروج از بازی")
    }
}

@Composable
internal fun BoxScope.BetweenTurnsExit(onClick: () -> Unit) {
    TurnExitButton(Modifier.align(Alignment.TopEnd).safeDrawingPadding().padding(12.dp), onClick)
}

/** Keep the middle of the header free for the clock and the landscape tilt hint. */
@Composable
internal fun TurnControls(
    paused: Boolean,
    onPauseChange: (Boolean) -> Unit,
    onExit: () -> Unit,
) {
    var confirming by rememberSaveable { mutableStateOf(false) }
    var resumeIfCancelled by rememberSaveable { mutableStateOf(false) }
    fun confirmExit() {
        resumeIfCancelled = !paused
        onPauseChange(true)
        confirming = true
    }

    BackHandler(enabled = !paused) { onPauseChange(true) }
    Row(
        Modifier.fillMaxWidth().safeDrawingPadding().padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FilledTonalIconButton(onClick = { onPauseChange(true) }) {
            Icon(Icons.Default.Pause, contentDescription = "توقف بازی")
        }
        TurnExitButton(onClick = ::confirmExit)
    }
    if (!paused) return
    if (confirming) {
        ExitConfirmDialog(
            visible = true,
            onConfirm = onExit,
            onDismiss = {
                confirming = false
                if (resumeIfCancelled) onPauseChange(false)
            },
        )
    } else {
        AlertDialog(
            onDismissRequest = { onPauseChange(false) },
            shape = kiShape(24.dp),
            title = { Text("بازی متوقفه") },
            text = { Text("زمان این نوبت نگه داشته شده.") },
            confirmButton = { Button(onClick = { onPauseChange(false) }) { Text("ادامهٔ بازی") } },
            dismissButton = { TextButton(onClick = ::confirmExit) { Text("خروج از بازی") } },
        )
    }
}
