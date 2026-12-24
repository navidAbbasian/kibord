package com.navidabbasian.kibord.online.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.navidabbasian.kibord.hub.Poster
import com.navidabbasian.kibord.hub.kind
import com.navidabbasian.kibord.hub.playCatalog
import com.navidabbasian.kibord.protocol.GameKind

@Composable
internal fun GameArt(game: GameKind, modifier: Modifier) {
    Poster(playCatalog.first { it.kind == game }, modifier)
}
