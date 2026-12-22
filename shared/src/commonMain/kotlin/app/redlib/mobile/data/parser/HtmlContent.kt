package app.redlib.mobile.data.parser

import com.fleeksoft.ksoup.Ksoup
import com.fleeksoft.ksoup.nodes.Element
import com.fleeksoft.ksoup.nodes.Node
import com.fleeksoft.ksoup.nodes.TextNode

/**
 * A platform-independent representation of Reddit's rendered markdown.
 * The UI layer turns these into Compose text and widgets.
 */
sealed interface ContentBlock

data class TextBlock(val text: RichText, val headingLevel: Int = 0) : ContentBlock
data class QuoteBlock(val blocks: List<ContentBlock>) : ContentBlock
data class CodeBlock(val code: String) : ContentBlock
data class ListBlock(val ordered: Boolean, val start: Int, val items: List<List<ContentBlock>>) : ContentBlock
data class ImageBlock(val url: String, val linkUrl: String?, val caption: String? = null) : ContentBlock
data class TableBlock(val header: List<RichText>?, val rows: List<List<RichText>>) : ContentBlock
data object RuleBlock : ContentBlock

enum class SpanKind { BOLD, ITALIC, STRIKE, CODE, SUPERSCRIPT, SUBSCRIPT, LINK, SPOILER }

data class Span(val kind: SpanKind, val start: Int, val end: Int, val href: String? = null)

/** An inline image (custom emote) occupying one placeholder character at [index]. */
data class InlineImage(val index: Int, val url: String, val widthPx: Int, val heightPx: Int)

data class RichText(val text: String, val spans: List<Span>, val images: List<InlineImage>) {
    fun isBlank(): Boolean = text.isBlank() && images.isEmpty()

    companion object {
        const val PLACEHOLDER = '￼'
        val EMPTY = RichText("", emptyList(), emptyList())
    }
}

object HtmlContent {

    private val BLOCK_TAGS = setOf(
        "p", "div", "blockquote", "ul", "ol", "pre", "h1", "h2", "h3", "h4", "h5", "h6",
        "hr", "table", "figure", "details", "section", "article", "center",
    )

    /** Parse an HTML fragment (used for search results, where the body arrives escaped). */
    fun parseFragment(html: String, baseUrl: String): List<ContentBlock> {
        if (html.isBlank()) return emptyList()
        return parse(Ksoup.parseBodyFragment(html, baseUrl).body())
    }

    /** Parse the children of [container] into blocks. */
    fun parse(container: Element?): List<ContentBlock> {
        if (container == null) return emptyList()
        val out = mutableListOf<ContentBlock>()
        parseInto(container.childNodes(), out)
        return out
    }

    private fun parseInto(nodes: List<Node>, out: MutableList<ContentBlock>) {
        val inline = RichTextBuilder()
        fun flush() {
            if (!inline.isBlank()) out += TextBlock(inline.build())
            inline.reset()
        }
        for (node in nodes) {
            when (node) {
                is TextNode -> inline.appendText(node.getWholeText())
                is Element -> {
                    val tag = node.normalName()
                    when {
                        tag in BLOCK_TAGS || tag == "li" -> {
                            flush()
                            block(node, out)
                        }
                        tag == "img" && !isEmote(node) -> {
                            flush()
                            imageBlock(node, null)?.let { out += it }
                        }
                        tag == "a" && isImageLink(node) -> {
                            flush()
                            imageBlock(node.selectFirst("img")!!, node.attr("href"))?.let { out += it }
                        }
                        else -> inlineElement(node, inline) { img -> flush(); out += img }
                    }
                }
                else -> Unit
            }
        }
        flush()
    }

    private fun block(el: Element, out: MutableList<ContentBlock>) {
        when (val tag = el.normalName()) {
            "p" -> paragraph(el, 0, out)
            "h1", "h2", "h3", "h4", "h5", "h6" -> paragraph(el, tag.substring(1).toInt(), out)
            "blockquote" -> {
                val inner = mutableListOf<ContentBlock>()
                parseInto(el.childNodes(), inner)
                if (inner.isNotEmpty()) out += QuoteBlock(inner)
            }
            "ul", "ol" -> {
                val items = el.children().filter { it.normalName() == "li" }.map { li ->
                    val inner = mutableListOf<ContentBlock>()
                    parseInto(li.childNodes(), inner)
                    inner.toList()
                }
                if (items.isNotEmpty()) {
                    out += ListBlock(tag == "ol", el.attr("start").toIntOrNull() ?: 1, items)
                }
            }
            "li" -> parseInto(el.childNodes(), out)
            "pre" -> out += CodeBlock(el.wholeText().trimEnd('\n', ' '))
            "hr" -> out += RuleBlock
            "table" -> table(el)?.let { out += it }
            "figure" -> {
                val img = el.selectFirst("img")
                if (img != null) {
                    val link = img.parents().firstOrNull { it.normalName() == "a" && it.hasAttr("href") }
                    val caption = el.selectFirst("figcaption")?.text()?.takeIf { it.isNotBlank() }
                    imageBlock(img, link?.attr("href"))?.let { out += it.copy(caption = caption) }
                } else {
                    parseInto(el.childNodes(), out)
                }
            }
            else -> parseInto(el.childNodes(), out) // div, details, section, ...
        }
    }

    private fun paragraph(el: Element, heading: Int, out: MutableList<ContentBlock>) {
        // A paragraph may contain block-level images (Reddit puts media inside <p> sometimes).
        val builder = RichTextBuilder()
        fun flush() {
            if (!builder.isBlank()) out += TextBlock(builder.build(), heading)
            builder.reset()
        }
        for (node in el.childNodes()) {
            when (node) {
                is TextNode -> builder.appendText(node.getWholeText())
                is Element -> when {
                    node.normalName() == "img" && !isEmote(node) -> {
                        flush(); imageBlock(node, null)?.let { out += it }
                    }
                    node.normalName() == "a" && isImageLink(node) -> {
                        flush(); imageBlock(node.selectFirst("img")!!, node.attr("href"))?.let { out += it }
                    }
                    node.normalName() in BLOCK_TAGS -> {
                        flush(); block(node, out)
                    }
                    else -> inlineElement(node, builder) { img -> flush(); out += img }
                }
                else -> Unit
            }
        }
        flush()
    }

    private fun table(el: Element): TableBlock? {
        val rows = el.select("tr")
        if (rows.isEmpty()) return null
        fun cells(tr: Element) = tr.children()
            .filter { it.normalName() == "td" || it.normalName() == "th" }
            .map { cell -> RichTextBuilder().also { b -> inlineChildren(cell, b) {} }.build() }
        val first = rows.first()!!
        val hasHeader = first.children().any { it.normalName() == "th" }
        val header = if (hasHeader) cells(first) else null
        val body = (if (hasHeader) rows.drop(1) else rows.toList()).map { cells(it) }
        return TableBlock(header, body)
    }

    private fun isEmote(img: Element): Boolean {
        val w = img.attr("width").toIntOrNull()
        val h = img.attr("height").toIntOrNull()
        if (img.attr("style").contains("vertical-align")) return true
        return w != null && h != null && w <= 64 && h <= 64
    }

    private fun isImageLink(a: Element): Boolean {
        if (!a.hasAttr("href")) return false
        val imgs = a.select("img")
        return imgs.size == 1 && !isEmote(imgs.first()!!) && a.text().isBlank()
    }

    private fun imageBlock(img: Element, href: String?): ImageBlock? {
        val src = img.absAttr("src") ?: return null
        return ImageBlock(src, href?.takeIf { it.isNotBlank() })
    }

    private fun inlineChildren(el: Element, b: RichTextBuilder, onBlockImage: (ImageBlock) -> Unit) {
        for (child in el.childNodes()) {
            when (child) {
                is TextNode -> b.appendText(child.getWholeText())
                is Element -> inlineElement(child, b, onBlockImage)
                else -> Unit
            }
        }
    }

    private fun inlineElement(el: Element, b: RichTextBuilder, onBlockImage: (ImageBlock) -> Unit) {
        val tag = el.normalName()
        val kind: SpanKind? = when (tag) {
            "strong", "b" -> SpanKind.BOLD
            "em", "i" -> SpanKind.ITALIC
            "del", "s", "strike" -> SpanKind.STRIKE
            "code" -> SpanKind.CODE
            "sup" -> SpanKind.SUPERSCRIPT
            "sub" -> SpanKind.SUBSCRIPT
            "a" -> if (el.hasAttr("href")) SpanKind.LINK else null
            "span" -> if (el.hasClass("md-spoiler-text")) SpanKind.SPOILER else null
            else -> null
        }
        when (tag) {
            "br" -> { b.newline(); return }
            "img" -> {
                if (isEmote(el)) {
                    el.absAttr("src")?.let { src ->
                        b.appendImage(src, el.attr("width").toIntOrNull() ?: 20, el.attr("height").toIntOrNull() ?: 20)
                    }
                } else {
                    imageBlock(el, null)?.let(onBlockImage)
                }
                return
            }
            "script", "style", "svg" -> return
        }
        val start = b.length
        if (kind == SpanKind.CODE) {
            b.appendRaw(el.wholeText())
        } else {
            inlineChildren(el, b, onBlockImage)
        }
        if (kind != null) b.addSpan(kind, start, if (kind == SpanKind.LINK) el.attr("href") else null)
    }
}

internal class RichTextBuilder {
    private val sb = StringBuilder()
    private val spans = mutableListOf<Span>()
    private val images = mutableListOf<InlineImage>()

    val length: Int get() = sb.length

    fun isBlank(): Boolean = sb.isBlank() && images.isEmpty()

    fun reset() {
        sb.setLength(0); spans.clear(); images.clear()
    }

    fun appendText(raw: String) {
        if (raw.isEmpty()) return
        var collapsed = WHITESPACE.replace(raw, " ")
        if (sb.isEmpty() || sb.last() == ' ' || sb.last() == '\n') collapsed = collapsed.trimStart(' ')
        sb.append(collapsed)
    }

    fun appendRaw(text: String) {
        sb.append(text)
    }

    fun newline() {
        // Drop trailing spaces before a hard line break.
        while (sb.isNotEmpty() && sb.last() == ' ') sb.setLength(sb.length - 1)
        sb.append('\n')
    }

    fun appendImage(url: String, w: Int, h: Int) {
        images += InlineImage(sb.length, url, w, h)
        sb.append(RichText.PLACEHOLDER)
    }

    fun addSpan(kind: SpanKind, start: Int, href: String?) {
        if (sb.length > start) spans += Span(kind, start, sb.length, href)
    }

    fun build(): RichText {
        // Trim leading/trailing whitespace while keeping span offsets valid.
        var startTrim = 0
        while (startTrim < sb.length && sb[startTrim].isWhitespace()) startTrim++
        var end = sb.length
        while (end > startTrim && sb[end - 1].isWhitespace()) end--
        val text = sb.substring(startTrim, end)
        val adjusted = spans.mapNotNull { s ->
            val ns = (s.start - startTrim).coerceIn(0, text.length)
            val ne = (s.end - startTrim).coerceIn(0, text.length)
            if (ne > ns) s.copy(start = ns, end = ne) else null
        }
        val imgs = images.mapNotNull { i ->
            val ni = i.index - startTrim
            if (ni in text.indices) i.copy(index = ni) else null
        }
        return RichText(text, adjusted, imgs)
    }

    private companion object {
        val WHITESPACE = Regex("[ \\t\\r\\n\\u000C]+")
    }
}

/** Absolute URL for an attribute, or null if missing/blank (Ksoup would otherwise return the base URL). */
internal fun Element.absAttr(name: String): String? {
    val raw = attr(name)
    if (raw.isBlank()) return null
    val abs = absUrl(name)
    return abs.ifBlank { raw }
}
