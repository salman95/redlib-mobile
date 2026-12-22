package app.redlib.mobile.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.redlib.mobile.data.parser.CodeBlock
import app.redlib.mobile.data.parser.ContentBlock
import app.redlib.mobile.data.parser.ImageBlock
import app.redlib.mobile.data.parser.ListBlock
import app.redlib.mobile.data.parser.QuoteBlock
import app.redlib.mobile.data.parser.RichText
import app.redlib.mobile.data.parser.RuleBlock
import app.redlib.mobile.data.parser.SpanKind
import app.redlib.mobile.data.parser.TableBlock
import app.redlib.mobile.data.parser.TextBlock
import app.redlib.mobile.ui.nav.LocalNavigator
import coil3.compose.AsyncImage

/** Renders Reddit's markdown (as parsed blocks) with native Compose widgets. */
@Composable
fun RichContent(
    blocks: List<ContentBlock>,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodyMedium,
) {
    if (blocks.isEmpty()) return
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        blocks.forEach { Block(it, style) }
    }
}

@Composable
private fun Block(block: ContentBlock, style: TextStyle) {
    val colors = MaterialTheme.colorScheme
    val navigator = LocalNavigator.current
    when (block) {
        is TextBlock -> {
            val s = when (block.headingLevel) {
                1 -> MaterialTheme.typography.titleLarge
                2 -> MaterialTheme.typography.titleMedium
                0 -> style
                else -> style.copy(fontWeight = FontWeight.Bold)
            }
            RichTextView(block.text, s)
        }
        is QuoteBlock -> {
            val bar = colors.outlineVariant
            Column(
                Modifier
                    .fillMaxWidth()
                    .drawBehind { drawRect(bar, size = Size(3.dp.toPx(), size.height)) }
                    .padding(start = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val quoteStyle = style.copy(color = colors.onSurfaceVariant)
                block.blocks.forEach { Block(it, quoteStyle) }
            }
        }
        is CodeBlock -> Surface(color = colors.surfaceContainerHighest, shape = RoundedCornerShape(8.dp)) {
            Text(
                block.code,
                Modifier.horizontalScroll(rememberScrollState()).padding(10.dp),
                style = style.copy(fontFamily = FontFamily.Monospace, fontSize = 13.sp, lineHeight = 18.sp),
                softWrap = false,
            )
        }
        is ListBlock -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            block.items.forEachIndexed { i, item ->
                Row {
                    Text(
                        if (block.ordered) "${block.start + i}." else "•",
                        Modifier.width(if (block.ordered) 26.dp else 16.dp),
                        style = style,
                        color = colors.onSurfaceVariant,
                    )
                    RichContent(item, Modifier.weight(1f), style)
                }
            }
        }
        is ImageBlock -> AutoSizeImage(
            url = block.url,
            contentDescription = block.caption,
            minAspectRatio = 0.6f,
            onClick = { navigator.openImage(block.url) },
        )
        is TableBlock -> TableView(block, style)
        RuleBlock -> HorizontalDivider()
    }
}

@Composable
private fun TableView(table: TableBlock, style: TextStyle) {
    val all = listOfNotNull(table.header) + table.rows
    val columns = all.maxOfOrNull { it.size } ?: 0
    if (columns == 0) return
    val widths = (0 until columns).map { c ->
        val chars = all.maxOf { row -> row.getOrNull(c)?.text?.length ?: 0 }
        (chars * 7 + 24).coerceIn(56, 220).dp
    }
    val divider = MaterialTheme.colorScheme.outlineVariant
    Column(Modifier.horizontalScroll(rememberScrollState())) {
        all.forEachIndexed { r, row ->
            val isHeader = r == 0 && table.header != null
            Row(Modifier.drawBehind { drawRect(divider, topLeft = androidx.compose.ui.geometry.Offset(0f, size.height - 1f), size = Size(size.width, 1f)) }) {
                for (c in 0 until columns) {
                    val cell = row.getOrNull(c) ?: RichText.EMPTY
                    RichTextView(
                        cell,
                        if (isHeader) style.copy(fontWeight = FontWeight.Bold) else style,
                        Modifier.width(widths[c]).padding(horizontal = 6.dp, vertical = 6.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun RichTextView(
    text: RichText,
    style: TextStyle,
    modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE,
) {
    val navigator = LocalNavigator.current
    val colors = MaterialTheme.colorScheme
    var revealed by remember(text) { mutableStateOf(emptySet<Int>()) }
    val annotated = remember(text, revealed, colors) {
        buildRichAnnotatedString(
            text, colors, revealed,
            onLink = { navigator.openLink(it) },
            onSpoiler = { idx -> revealed = revealed + idx },
        )
    }
    val inline = remember(text) {
        text.images.associate { img ->
            val big = img.heightPx >= 40
            val h = if (big) 2.4f else 1.3f
            val w = h * (img.widthPx.toFloat() / img.heightPx.coerceAtLeast(1)).coerceIn(0.5f, 4f)
            "img${img.index}" to InlineTextContent(Placeholder(w.em, h.em, PlaceholderVerticalAlign.TextCenter)) {
                AsyncImage(img.url, null, Modifier.fillMaxSize())
            }
        }
    }
    Text(
        annotated,
        modifier,
        style = style,
        inlineContent = inline,
        maxLines = maxLines,
        overflow = if (maxLines == Int.MAX_VALUE) TextOverflow.Clip else TextOverflow.Ellipsis,
    )
}

private fun buildRichAnnotatedString(
    rt: RichText,
    colors: ColorScheme,
    revealed: Set<Int>,
    onLink: (String) -> Unit,
    onSpoiler: (Int) -> Unit,
): AnnotatedString = buildAnnotatedString {
    // Text, with inline images as placeholders at their exact offsets.
    var pos = 0
    for (img in rt.images.sortedBy { it.index }) {
        if (img.index < pos) continue
        append(rt.text.substring(pos, img.index))
        appendInlineContent("img${img.index}", RichText.PLACEHOLDER.toString())
        pos = img.index + 1
    }
    if (pos < rt.text.length) append(rt.text.substring(pos))

    val linkStyles = TextLinkStyles(
        style = SpanStyle(color = colors.primary),
        pressedStyle = SpanStyle(color = colors.primary, textDecoration = TextDecoration.Underline),
    )
    rt.spans.forEachIndexed { i, span ->
        val (s, e) = span.start to span.end.coerceAtMost(length)
        if (e <= s) return@forEachIndexed
        when (span.kind) {
            SpanKind.BOLD -> addStyle(SpanStyle(fontWeight = FontWeight.Bold), s, e)
            SpanKind.ITALIC -> addStyle(SpanStyle(fontStyle = androidx.compose.ui.text.font.FontStyle.Italic), s, e)
            SpanKind.STRIKE -> addStyle(SpanStyle(textDecoration = TextDecoration.LineThrough), s, e)
            SpanKind.CODE -> addStyle(SpanStyle(fontFamily = FontFamily.Monospace, background = colors.surfaceContainerHighest), s, e)
            SpanKind.SUPERSCRIPT -> addStyle(SpanStyle(baselineShift = BaselineShift.Superscript, fontSize = 0.8.em), s, e)
            SpanKind.SUBSCRIPT -> addStyle(SpanStyle(baselineShift = BaselineShift.Subscript, fontSize = 0.8.em), s, e)
            SpanKind.LINK -> {
                val href = span.href.orEmpty()
                addLink(LinkAnnotation.Clickable("link$i", linkStyles) { onLink(href) }, s, e)
            }
            SpanKind.SPOILER -> {
                if (i in revealed) {
                    addStyle(SpanStyle(background = colors.surfaceContainerHighest), s, e)
                } else {
                    // The style must be on the link itself, or the theme's link colour makes the text readable.
                    val hidden = SpanStyle(color = colors.onSurfaceVariant, background = colors.onSurfaceVariant)
                    addLink(LinkAnnotation.Clickable("spoiler$i", TextLinkStyles(hidden)) { onSpoiler(i) }, s, e)
                }
            }
        }
    }
}
