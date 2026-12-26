package com.sophia.music.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.sophia.music.R
import com.sophia.music.graph
import com.sophia.music.ui.components.PageGutter
import com.sophia.music.ui.theme.Sophia

/** "Continue from <device>": the song the account's other device was playing, one tap from carrying on here. */
@Composable
fun HandoffCard(modifier: Modifier = Modifier) {
    val graph = LocalContext.current.graph
    val offer by graph.handoff.offer.collectAsState()
    AnimatedVisibility(
        visible = offer != null,
        enter = expandVertically(tween(300)) + fadeIn(tween(300)),
        exit = shrinkVertically(tween(200)) + fadeOut(tween(200)),
        modifier = modifier,
    ) {
        val o = offer ?: return@AnimatedVisibility
        Row(
            Modifier
                .padding(horizontal = PageGutter)
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.large)
                .background(Sophia.bg1)
                .clickable {
                    graph.handoff.dismiss()
                    graph.player.play(listOf(o.song), source = null, startMs = o.positionMs)
                }
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AsyncImage(
                o.song.thumbnail, null, contentScale = ContentScale.Crop,
                modifier = Modifier.size(52.dp).clip(RoundedCornerShape(10.dp)).background(Sophia.bg3),
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.handoff_title, o.deviceName), style = MaterialTheme.typography.labelLarge, color = Sophia.accent,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(o.song.title, style = MaterialTheme.typography.titleMedium, color = Sophia.fg0, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (o.song.artistLine.isNotBlank()) {
                    Text(o.song.artistLine, style = MaterialTheme.typography.bodySmall, color = Sophia.fg2, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier.size(40.dp).clip(CircleShape).background(Sophia.fg0),
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(R.drawable.ph_play_fill), stringResource(R.string.handoff_play), tint = Sophia.bg0, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(4.dp))
            Box(
                Modifier.size(40.dp).clip(CircleShape).clickable { graph.handoff.dismiss() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(R.drawable.ph_x), stringResource(R.string.handoff_dismiss), tint = Sophia.fg2, modifier = Modifier.size(18.dp))
            }
        }
    }
}
