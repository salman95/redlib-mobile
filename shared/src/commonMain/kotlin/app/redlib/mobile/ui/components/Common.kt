package app.redlib.mobile.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.redlib.mobile.data.model.Flair
import app.redlib.mobile.data.net.RedlibException
import app.redlib.mobile.data.parser.RedlibPageException
import app.redlib.mobile.platform.NetworkProblem
import app.redlib.mobile.platform.networkProblem
import coil3.compose.AsyncImage

fun friendlyError(t: Throwable?): String = when (t) {
    null -> "Something went wrong"
    is RedlibPageException -> t.message ?: "Redlib returned an error"
    is RedlibException -> t.message ?: "Something went wrong"
    else -> when (networkProblem(t)) {
        NetworkProblem.HOST_NOT_FOUND -> "Can't find your instance. Check the address, and that you're on the right network or VPN."
        NetworkProblem.CONNECTION_REFUSED -> "Couldn't connect to your instance. Is it running and reachable from this phone?"
        NetworkProblem.TIMEOUT -> "Your instance took too long to answer."
        NetworkProblem.OFFLINE -> "No connection. If you're online, check that this app is allowed to use your local network."
        NetworkProblem.INSECURE -> "Secure connection failed. For self-signed certificates, install and trust the CA on this phone."
        null -> t.message ?: t::class.simpleName ?: "Something went wrong"
    }
}

@Composable
fun LoadingState(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
    }
}

@Composable
fun ErrorState(
    error: Throwable?,
    modifier: Modifier = Modifier,
    onRetry: (() -> Unit)? = null,
    action: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(Icons.Outlined.CloudOff, null, Modifier.size(40.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            friendlyError(error),
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        action?.invoke()
        if (onRetry != null) OutlinedButton(onClick = onRetry) { Text("Retry") }
    }
}

@Composable
fun EmptyState(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier.fillMaxWidth().padding(32.dp),
        textAlign = TextAlign.Center,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
fun FooterLoading() {
    Box(Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 3.dp)
    }
}

@Composable
fun FooterError(error: Throwable?, onRetry: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(friendlyError(error), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Button(onClick = onRetry) { Text("Try again") }
    }
}

/** Letter avatar coloured from the name, replaced by the real icon when one is known. */
@Composable
fun CommunityAvatar(name: String, iconUrl: String?, size: Dp, modifier: Modifier = Modifier) {
    val palette = remember {
        listOf(0xFFE57373, 0xFF64B5F6, 0xFF81C784, 0xFFFFB74D, 0xFFBA68C8, 0xFF4DB6AC, 0xFFF06292, 0xFF90A4AE)
    }
    val bg = Color(palette[(name.lowercase().hashCode() and 0x7fffffff) % palette.size])
    Box(modifier.size(size).clip(CircleShape).background(bg), contentAlignment = Alignment.Center) {
        Text(
            name.trimStart('_').take(1).uppercase(),
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = (size.value * 0.45f).sp,
        )
        if (!iconUrl.isNullOrBlank()) {
            AsyncImage(iconUrl, null, Modifier.size(size).clip(CircleShape), contentScale = ContentScale.Crop)
        }
    }
}

@Composable
fun Tag(text: String, color: Color, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = 0.15f))
            .padding(horizontal = 6.dp, vertical = 2.dp),
        color = color,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
    )
}

@Composable
fun FlairChip(flair: Flair, modifier: Modifier = Modifier) {
    val bg = parseCssColor(flair.backgroundColor) ?: MaterialTheme.colorScheme.secondaryContainer
    val fg = parseCssColor(flair.textColor)?.takeIf { flair.backgroundColor.isNotBlank() }
        ?: MaterialTheme.colorScheme.onSecondaryContainer
    Text(
        flair.text,
        modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        color = fg,
        style = MaterialTheme.typography.labelSmall,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

fun parseCssColor(css: String?): Color? {
    val v = css?.trim()?.lowercase().orEmpty()
    if (v.isEmpty() || v == "transparent") return null
    return when (v) {
        "black", "dark" -> Color.Black
        "white", "light" -> Color.White
        else -> runCatching {
            val hex = v.removePrefix("#")
            val full = when (hex.length) {
                3 -> hex.map { "$it$it" }.joinToString("")
                6, 8 -> hex
                else -> return null
            }
            val n = full.toLong(16)
            if (full.length == 6) Color(0xFF000000 or n) else Color(n)
        }.getOrNull()
    }
}

val PostSorts = listOf("hot", "new", "top", "rising", "controversial")
val UserSorts = listOf("new", "hot", "top", "controversial")
val CommentSorts = listOf("confidence", "top", "new", "controversial", "old")
val SearchSorts = listOf("relevance", "hot", "top", "new", "comments")
val Timeframes = listOf("hour", "day", "week", "month", "year", "all")

fun sortLabel(sort: String): String = when (sort) {
    "confidence" -> "Best"
    "comments" -> "Most comments"
    else -> sort.replaceFirstChar { it.uppercase() }
}

fun timeframeLabel(t: String): String = when (t) {
    "hour" -> "Past hour"
    "day" -> "Today"
    "week" -> "This week"
    "month" -> "This month"
    "year" -> "This year"
    "all" -> "All time"
    else -> t
}

/**
 * Sort button + menu. For sorts in [timeframeSorts] a second menu asks for the time range.
 */
@Composable
fun SortMenuButton(
    sorts: List<String>,
    current: String,
    onSelect: (sort: String, timeframe: String?) -> Unit,
    timeframeSorts: Set<String> = setOf("top", "controversial"),
) {
    var open by remember { mutableStateOf(false) }
    var pendingSort by remember { mutableStateOf<String?>(null) }
    Box {
        IconButton(onClick = { open = true }) { Icon(Icons.AutoMirrored.Filled.Sort, "Sort") }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            sorts.forEach { s ->
                DropdownMenuItem(
                    text = {
                        Text(sortLabel(s), fontWeight = if (s == current) FontWeight.Bold else FontWeight.Normal)
                    },
                    onClick = {
                        open = false
                        if (s in timeframeSorts) pendingSort = s else onSelect(s, null)
                    },
                )
            }
        }
        DropdownMenu(expanded = pendingSort != null, onDismissRequest = { pendingSort = null }) {
            Timeframes.forEach { t ->
                DropdownMenuItem(
                    text = { Text(timeframeLabel(t)) },
                    onClick = {
                        val s = pendingSort
                        pendingSort = null
                        if (s != null) onSelect(s, t)
                    },
                )
            }
        }
    }
}
