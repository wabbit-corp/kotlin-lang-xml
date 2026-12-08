package one.wabbit.lang.xml

import kotlinx.serialization.Serializable

@Serializable
data class XmlDecodeResult(
    val text: String,
    val unresolvedReferences: List<String>,
)

/**
 * Resolves one XML 1.0 predefined entity or numeric character reference name (without `&` / `;`),
 * or returns `null` if unknown or outside the XML 1.0 §2.2 `Char` range.
 */
fun decodeXmlEntity(name: String): String? =
    when {
        name == "amp" -> "&"
        name == "lt" -> "<"
        name == "gt" -> ">"
        name == "apos" -> "'"
        name == "quot" -> "\""
        name.startsWith("#") -> {
            val id = name.substring(1)
            val codePoint =
                if (id.startsWith("x")) {
                    val hex = id.substring(1)
                    if (
                        hex.isNotEmpty() &&
                            hex.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }
                    ) {
                        hex.trimStart('0').ifEmpty { "0" }.toIntOrNull(16)
                    } else {
                        null
                    }
                } else {
                    if (id.isNotEmpty() && id.all { it in '0'..'9' }) {
                        id.trimStart('0').ifEmpty { "0" }.toIntOrNull(10)
                    } else {
                        null
                    }
                }
            if (codePoint != null && isValidXmlChar(codePoint)) {
                encodeXmlCodePoint(codePoint)
            } else {
                null
            }
        }
        else -> null
    }

/**
 * Single-pass XML 1.0 character-reference decoder (never double-decodes: `&amp;lt;` -> `&lt;`).
 *
 * Validates XML 1.0 §2.2 `Char` code points and encodes supplementary scalar values
 * (`U+10000..U+10FFFF`) as UTF-16 surrogate pairs. Unrecognized or out-of-range references stay
 * literal in [XmlDecodeResult.text] and are recorded verbatim (e.g. `&foo;`, `&#xD800;`) in
 * [XmlDecodeResult.unresolvedReferences].
 *
 * When [normalizeAttributeWhitespace] is `true`, literal `\r\n`, `\r`, `\n`, and `\t` (but NOT
 * numeric character references such as `&#10;`, `&#13;`, or `&#9;`) normalize to `' '` per XML 1.0
 * §3.3.3.
 */
fun decodeXmlText(
    raw: String,
    normalizeAttributeWhitespace: Boolean = false,
): XmlDecodeResult {
    if (raw.isEmpty()) {
        return XmlDecodeResult(text = "", unresolvedReferences = emptyList())
    }

    val sb = StringBuilder(raw.length)
    var unresolved: MutableList<String>? = null
    var i = 0
    val len = raw.length

    while (i < len) {
        val ch = raw[i]
        if (normalizeAttributeWhitespace) {
            when (ch) {
                '\r' -> {
                    sb.append(' ')
                    i += if (i + 1 < len && raw[i + 1] == '\n') 2 else 1
                    continue
                }
                '\n', '\t' -> {
                    sb.append(' ')
                    i++
                    continue
                }
            }
        }

        if (ch == '&') {
            val nextIndex = i + 1
            if (nextIndex < len && raw[nextIndex] == '#') {
                var j = nextIndex + 1
                while (
                    j < len &&
                        raw[j] != ';' &&
                        raw[j] != '&' &&
                        raw[j] != '<' &&
                        !raw[j].isXmlRefWhitespace()
                ) {
                    j++
                }
                if (j < len && raw[j] == ';' && j > nextIndex + 1) {
                    val refName = raw.substring(nextIndex, j)
                    val decoded = decodeXmlEntity(refName)
                    if (decoded != null) {
                        sb.append(decoded)
                    } else {
                        val literal = raw.substring(i, j + 1)
                        sb.append(literal)
                        if (unresolved == null) unresolved = mutableListOf()
                        unresolved.add(literal)
                    }
                    i = j + 1
                    continue
                }
            } else if (nextIndex < len) {
                val firstCp = readCodePointAt(raw, nextIndex)
                if (firstCp.isXmlRefNameStartChar()) {
                    var j = nextIndex + if (firstCp > 0xFFFF) 2 else 1
                    while (j < len) {
                        val cp = readCodePointAt(raw, j)
                        if (!cp.isXmlRefNameChar()) break
                        j += if (cp > 0xFFFF) 2 else 1
                    }
                    if (j < len && raw[j] == ';') {
                        val refName = raw.substring(nextIndex, j)
                        val decoded = decodeXmlEntity(refName)
                        if (decoded != null) {
                            sb.append(decoded)
                        } else {
                            val literal = raw.substring(i, j + 1)
                            sb.append(literal)
                            if (unresolved == null) unresolved = mutableListOf()
                            unresolved.add(literal)
                        }
                        i = j + 1
                        continue
                    }
                }
            }
        }

        sb.append(ch)
        i++
    }

    return XmlDecodeResult(
        text = sb.toString(),
        unresolvedReferences = unresolved ?: emptyList(),
    )
}

private fun readCodePointAt(s: String, index: Int): Int {
    val hi = s[index]
    if (hi.isHighSurrogate() && index + 1 < s.length) {
        val lo = s[index + 1]
        if (lo.isLowSurrogate()) {
            return 0x10000 + (((hi.code - 0xD800) shl 10) or (lo.code - 0xDC00))
        }
    }
    return hi.code
}

private fun Char.isXmlRefWhitespace(): Boolean =
    this == ' ' || this == '\t' || this == '\r' || this == '\n'

private fun Int.isXmlRefNameStartChar(): Boolean =
    when {
        this == ':'.code -> true
        this in 'A'.code..'Z'.code -> true
        this == '_'.code -> true
        this in 'a'.code..'z'.code -> true
        this in 0xC0..0xD6 -> true
        this in 0xD8..0xF6 -> true
        this in 0xF8..0x2FF -> true
        this in 0x370..0x37D -> true
        this in 0x37F..0x1FFF -> true
        this in 0x200C..0x200D -> true
        this in 0x2070..0x218F -> true
        this in 0x2C00..0x2FEF -> true
        this in 0x3001..0xD7FF -> true
        this in 0xF900..0xFDCF -> true
        this in 0xFDF0..0xFFFD -> true
        this in 0x10000..0xEFFFF -> true
        else -> false
    }

private fun Int.isXmlRefNameChar(): Boolean =
    when {
        isXmlRefNameStartChar() -> true
        this == '-'.code -> true
        this == '.'.code -> true
        this in '0'.code..'9'.code -> true
        this == 0xB7 -> true
        this in 0x0300..0x036F -> true
        this in 0x203F..0x2040 -> true
        else -> false
    }

private fun isValidXmlChar(codePoint: Int): Boolean =
    codePoint == 0x9 ||
        codePoint == 0xA ||
        codePoint == 0xD ||
        codePoint in 0x20..0xD7FF ||
        codePoint in 0xE000..0xFFFD ||
        codePoint in 0x10000..0x10FFFF

private fun encodeXmlCodePoint(codePoint: Int): String =
    if (codePoint <= 0xFFFF) {
        codePoint.toChar().toString()
    } else {
        val offset = codePoint - 0x10000
        val high = ((offset ushr 10) + 0xD800).toChar()
        val low = ((offset and 0x3FF) + 0xDC00).toChar()
        charArrayOf(high, low).concatToString()
    }
