package app.redlib.mobile.ui.screens

import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.redlib.mobile.data.model.PostType
import app.redlib.mobile.data.prefs.SavedPost
import app.redlib.mobile.ui.components.EmptyState
import app.redlib.mobile.ui.components.FlairChip
import app.redlib.mobile.ui.components.Tag
import app.redlib.mobile.ui.nav.LocalAppContainer
import app.redlib.mobile.ui.nav.LocalNavigator
import app.redlib.mobile.ui.theme.NsfwColor
import app.redlib.mobile.ui.theme.SpoilerColor
import coil.compose.AsyncImage
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SavedScreen() {
    val container = LocalAppContainer.current
    val navigator = LocalNavigator.current
    val saved by container.saved.saved.collectAsStateWithLifecycle()
    val settings by container.settings.settings.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = { IconButton(onClick = navigator::back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                title = {
                    Column {
                        Text("Saved posts")
                        Text(
                            "${saved.size} saved on this phone",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        if (saved.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding)) {
                EmptyState("Nothing saved yet.\nTap the bookmark on any post to keep it here. Saved posts are stored on this phone only.")
            }
        } else {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 12.dp)) {
                items(saved, key = { "sv_" + it.id }) { item ->
                    SavedPostRow(
                        item = item,
                        blurPreview = (item.isNsfw && settings.blurNsfw) || (item.isSpoiler && settings.blurSpoilers),
                        onOpen = { navigator.openPost(item.permalink) },
                        onRemove = {
                            container.saved.remove(item.id)
                            scope.launch {
                                val result = snackbar.showSnackbar("Removed from saved", actionLabel = "Undo", duration = SnackbarDuration.Short)
                                if (result == SnackbarResult.ActionPerformed) container.saved.restore(item)
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun SavedPostRow(item: SavedPost, blurPreview: Boolean, onOpen: () -> Unit, onRemove: () -> Unit) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.fillMaxWidth().clickable(onClick = onOpen)) {
        Row(Modifier.padding(start = 16.dp, end = 4.dp, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "${item.communityLabel} · u/${item.author}",
                    style = MaterialTheme.typography.labelMedium,
                    color = muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(item.title, style = MaterialTheme.typography.titleSmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
                if (item.isNsfw || item.isSpoiler || item.flair != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (item.isNsfw) Tag("NSFW", NsfwColor)
                        if (item.isSpoiler) Tag("SPOILER", SpoilerColor)
                        item.flair?.let { FlairChip(app.redlib.mobile.data.model.Flair(it, "", "")) }
                    }
                }
                Text(
                    listOfNotNull(
                        "↑ ${item.score}".takeIf { item.score.isNotBlank() },
                        "${item.commentCount} comments".takeIf { item.commentCount.isNotBlank() },
                        item.domain,
                        "saved " + DateUtils.getRelativeTimeSpanString(item.savedAt, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS),
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall,
                    color = muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(10.dp))
            SavedThumb(item, blurPreview)
            IconButton(onClick = onRemove) {
                Icon(Icons.Filled.Bookmark, "Remove from saved", tint = MaterialTheme.colorScheme.primary)
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    }
}

@Composable
private fun SavedThumb(item: SavedPost, blur: Boolean) {
    val icon = when (item.type) {
        PostType.VIDEO, PostType.GIF -> Icons.Filled.PlayArrow
        PostType.GALLERY -> Icons.Outlined.Collections
        PostType.LINK -> Icons.Outlined.Link
        else -> null
    }
    if (item.previewImage == null && icon == null) return
    Box(
        Modifier.size(64.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest),
        contentAlignment = Alignment.Center,
    ) {
        if (item.previewImage != null) {
            AsyncImage(
                item.previewImage, null,
                Modifier.fillMaxSize().then(if (blur) Modifier.blur(16.dp) else Modifier),
                contentScale = ContentScale.Crop,
            )
        }
        if (icon != null) {
            val onImage = item.previewImage != null
            Box(
                Modifier.size(28.dp).clip(RoundedCornerShape(50)).background(if (onImage) Color.Black.copy(alpha = 0.45f) else Color.Transparent),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, null, tint = if (onImage) Color.White else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
            }
        }
    }
}
