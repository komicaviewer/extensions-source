package com.twkevinzhang.newshub.extension.twocat.komica2.session

/** JS string literals as an unrolled loop: `(?:a|b)*` recurses per character and overflows small stacks. */
private const val JS_STRING = """([^'\\]*+(?:\\.[^'\\]*+)*+)"""
private val PACKED = Regex("""\}\('$JS_STRING',(\d+),(\d+),'$JS_STRING'\.split\('\|'\)""")
private val ENCODED = Regex("""\.qp\("([A-Za-z0-9+/]+)"\)""")
private val VIDEO_SRC = Regex("""\.src='([^']+\.(?:mp4|webm))'""", RegexOption.IGNORE_CASE)
/** The viewer page serves the file only to requests referred from 2cat.uk. */
internal const val VIEWER_REFERER = "https://2cat.uk/"
private const val BASE64 = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"

/**
 * A gated video's `src/` URL serves a viewer page, not the file. Its script is a p,a,c,k,e,d packer
 * wrapping a base64 + Huffman payload that sets `<video src>` to `img.2cat.uk/cache/<name>.<hash>.<ext>`;
 * the hash cannot be derived, so the payload is decoded here (never executed).
 */
internal fun parseViewerVideoUrl(html: String): String? = runCatching {
    val (payload, radix, count, words) = PACKED.find(html)?.destructured ?: return null
    val decoder = unpack(payload.unescapeJs(), radix.toInt(), count.toInt(), words.unescapeJs().split('|'))
    val encoded = ENCODED.find(decoder)?.groupValues?.get(1) ?: return null
    val script = huffmanDecode(base64Decode(encoded))
    VIDEO_SRC.find(script)?.groupValues?.get(1)?.let { if (it.startsWith("//")) "https:$it" else it }
}.getOrNull()

private fun String.unescapeJs() = replace(Regex("""\\(.)"""), "$1")

private fun unpack(payload: String, radix: Int, count: Int, words: List<String>): String {
    fun encode(c: Int): String =
        (if (c < radix) "" else encode(c / radix)) +
            (c % radix).let { if (it > 35) (it + 29).toChar().toString() else it.toString(36) }
    val dictionary = (count - 1 downTo 0).associate { encode(it) to (words.getOrNull(it)?.ifEmpty { null } ?: encode(it)) }
    return Regex("""\b\w+\b""").replace(payload) { dictionary[it.value] ?: it.value }
}

private fun base64Decode(text: String): String {
    val out = StringBuilder()
    var buffer = 0
    var bits = 0
    for (ch in text) {
        buffer = (buffer shl 6) or BASE64.indexOf(ch)
        bits += 6
        if (bits >= 8) {
            bits -= 8
            out.append(((buffer ushr bits) and 0xFF).toChar())
        }
    }
    return out.toString()
}

private class Node(val value: Char? = null) {
    var zero: Node? = null
    var one: Node? = null
}

/** Tree as (symbol, depth digit) pairs in pre-order, then a 32-bit symbol count and MSB-first code words. */
private fun huffmanDecode(data: String): String {
    var index = 0
    fun isLeafAt(depth: Int) = data.getOrNull(index + 1)?.digitToIntOrNull() == depth
    fun build(depth: Int): Node = Node().apply {
        zero = if (isLeafAt(depth + 1)) Node(data[index]).also { index += 2 } else build(depth + 1)
        one = if (isLeafAt(depth + 1)) Node(data[index]).also { index += 2 } else build(depth + 1)
    }
    val root = build(0)
    fun word(at: Int) = (0 until 4).fold(0) { acc, i -> (acc shl 8) or (data.getOrNull(at + i)?.code ?: 0) }

    var offset = index
    val count = word(offset)
    offset += 4
    var bit = 32
    val out = StringBuilder()
    repeat(count) {
        var node = root
        while (node.value == null) {
            val set = (word(offset) ushr (bit - 1)) and 1
            if (--bit == 0) {
                offset += 4
                bit = 32
            }
            node = checkNotNull(if (set == 1) node.one else node.zero)
        }
        out.append(node.value)
    }
    return out.toString()
}

private val VIEWER_URL = Regex("""^https://img\.2cat\.uk/([^/]+)/src/(\d+)\.\w+$""")

/** Thumbnail of a gated video given its viewer page URL; null for any other URL. */
internal fun gatedVideoThumbnail(viewerUrl: String): String? =
    VIEWER_URL.find(viewerUrl)?.destructured?.let { (slug, name) -> "https://img.2cat.uk/$slug/thumb/${name}s.jpg" }
