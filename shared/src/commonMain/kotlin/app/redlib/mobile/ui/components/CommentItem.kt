package app.redlib.mobile.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.redlib.mobile.data.model.Comment
import app.redlib.mobile.data.model.MoreComments
import app.redlib.mobile.ui.nav.LocalNavigator
import app.redlib.mobile.ui.theme.AdminColor
import app.redlib.mobile.ui.theme.DepthColors
import app.redlib.mobile.ui.theme.ModColor

private const val INDENT_DP = 12
private const val MAX_VISUAL_DEPTH = 8

private fun indentFor(depth: Int): Dp = (depth.coerceAtMost(MAX_VISUAL_DEPTH) * INDENT_DP).dp

/** Indents a row and draws the coloured thread line on its left edge. */
private fun Modifier.threadLine(depth: Int): Modifier =
    this.padding(start = indentFor(depth)).then(
        if (depth == 0) Modifier
        else Modifier.drawBehind {
            val color = DepthColors[(depth - 1) % DepthColors.size]
            drawLine(color, Offset(1.dp.toPx(), 0f), Offset(1.dp.toPx(), size.height), strokeWidth = 2.dp.toPx())
        },
    )

@Composable
fun CommentRow(comment: Comment, collapsed: Boolean, onToggle: () -> Unit) {
    val navigator = LocalNavigator.current
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .padding(start = 8.dp)
            .threadLine(comment.depth)
            .padding(start = if (comment.depth == 0) 6.dp else 10.dp, end = 14.dp, top = 8.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Left group takes all free space, so the score below is always flush right.
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                val nameColor = when {
                    comment.distinguished == "admin" -> AdminColor
                    comment.distinguished == "moderator" -> ModColor
                    comment.isOp -> colors.primary
                    else -> colors.onSurface
                }
                Text(
                    if (comment.isDeletedAuthor) "[deleted]" else comment.author,
                    Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .then(if (comment.isDeletedAuthor) Modifier else Modifier.clickable { navigator.openUser(comment.author) }),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = nameColor,
                    maxLines = 1,
                )
                if (comment.isOp) Badge("OP", colors.primary)
                if (comment.distinguished == "moderator") Badge("MOD", ModColor)
                if (comment.distinguished == "admin") Badge("ADMIN", AdminColor)
                comment.authorFlair?.let {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        it,
                        Modifier.weight(1f, fill = false),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    buildString {
                        append(" · ").append(comment.relativeTime)
                        if (comment.edited != null) append(" · edited")
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            Spacer(Modifier.width(8.dp))
            if (collapsed) {
                val hiddenCount = comment.descendantCount()
                if (hiddenCount > 0) {
                    Text("+$hiddenCount  ", style = MaterialTheme.typography.labelMedium, color = colors.primary)
                }
                Icon(Icons.Outlined.ExpandMore, "Expand", Modifier.size(18.dp), tint = colors.onSurfaceVariant)
            } else {
                Icon(Icons.Outlined.ArrowUpward, null, Modifier.size(14.dp), tint = colors.onSurfaceVariant)
                Text(" ${comment.score}", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
            }
        }
        if (!collapsed) {
            when {
                comment.isFiltered -> Text(
                    "Filtered content",
                    style = MaterialTheme.typography.bodyMedium,
                    fontStyle = FontStyle.Italic,
                    color = colors.onSurfaceVariant,
                )
                else -> RichContent(comment.body)
            }
        }
    }
}

@Composable
private fun Badge(text: String, color: androidx.compose.ui.graphics.Color) {
    Spacer(Modifier.width(6.dp))
    Tag(text, color)
}

@Composable
fun MoreCommentsRow(more: MoreComments, loading: Boolean, onLoadCursor: () -> Unit) {
    val navigator = LocalNavigator.current
    Row(
        Modifier.fillMaxWidth().padding(start = 8.dp).threadLine(more.depth).padding(start = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val label = when {
            more.threadPath != null -> if (more.count > 0) "Continue thread (${more.count} more)" else "Continue thread"
            more.count > 0 -> "Load ${more.count} more comments"
            else -> "Load more comments"
        }
        TextButton(
            onClick = {
                val path = more.threadPath
                if (path != null) navigator.openPost(path) else onLoadCursor()
            },
            enabled = !loading,
        ) {
            if (loading) {
                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
            }
            Text(label)
        }
    }
}
