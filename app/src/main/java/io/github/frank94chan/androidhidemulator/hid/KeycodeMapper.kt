package io.github.frank94chan.androidhidemulator.hid

/**
 * Maps standard characters to HID Keycodes and Shift modifier pairs,
 * and normalizes common full-width CJK punctuation into ASCII equivalents.
 */
object KeycodeMapper {

    data class KeyStroke(
        val hidUsage: Int,
        val modifiers: Int = 0
    )

    private val FULL_WIDTH_PUNCTUATION_MAP: Map<Char, Char> = mapOf(
        '，' to ',',
        '。' to '.',
        '！' to '!',
        '？' to '?',
        '；' to ';',
        '：' to ':',
        '“' to '"',
        '”' to '"',
        '‘' to '\'',
        '’' to '\'',
        '（' to '(',
        '）' to ')',
        '【' to '[',
        '】' to ']',
        '《' to '<',
        '》' to '>',
        '、' to '\\',
        '～' to '~',
        '—' to '-',
        '－' to '-',
        '…' to '.',
        '·' to '.',
        '　' to ' '
    )

    /**
     * Converts common full-width Chinese punctuation & full-width ASCII digits/letters
     * into standard ASCII characters so HID keyboards never silently drop punctuation.
     */
    fun normalizeFullWidthPunctuation(text: String): String {
        if (text.isEmpty()) return text
        val sb = StringBuilder(text.length)
        for (c in text) {
            if (c == '\r') continue
            val mapped = FULL_WIDTH_PUNCTUATION_MAP[c]
            when {
                mapped != null -> sb.append(mapped)
                c in '\uFF01'..'\uFF5E' -> sb.append((c.code - 0xFEE0).toChar())
                else -> sb.append(c)
            }
        }
        return sb.toString()
    }

    /**
     * Returns distinct symbols in [text] (after normalization) that cannot be emitted via
     * standard USB/BT HID ASCII scan codes (e.g. Hanzi / emoji).
     */
    fun findUnmappableChars(text: String): List<String> {
        val normalized = normalizeFullWidthPunctuation(text)
        val result = LinkedHashSet<String>()
        var i = 0
        while (i < normalized.length) {
            val c = normalized[i]
            if (Character.isHighSurrogate(c) &&
                i + 1 < normalized.length &&
                Character.isLowSurrogate(normalized[i + 1])
            ) {
                result.add(normalized.substring(i, i + 2))
                i += 2
            } else {
                if (charToKeyStroke(c) == null) {
                    result.add(c.toString())
                }
                i++
            }
        }
        return result.toList()
    }

    fun charToKeyStroke(c: Char): KeyStroke? {
        return when (c) {
            in 'a'..'z' -> KeyStroke(HidConstants.KEY_A + (c - 'a'))
            in 'A'..'Z' -> KeyStroke(HidConstants.KEY_A + (c - 'A'), HidConstants.MOD_LSHIFT)
            in '1'..'9' -> KeyStroke(HidConstants.KEY_1 + (c - '1'))
            '0' -> KeyStroke(HidConstants.KEY_0)
            '!' -> KeyStroke(HidConstants.KEY_1, HidConstants.MOD_LSHIFT)
            '@' -> KeyStroke(HidConstants.KEY_2, HidConstants.MOD_LSHIFT)
            '#' -> KeyStroke(HidConstants.KEY_3, HidConstants.MOD_LSHIFT)
            '$' -> KeyStroke(HidConstants.KEY_4, HidConstants.MOD_LSHIFT)
            '%' -> KeyStroke(HidConstants.KEY_5, HidConstants.MOD_LSHIFT)
            '^' -> KeyStroke(HidConstants.KEY_6, HidConstants.MOD_LSHIFT)
            '&' -> KeyStroke(HidConstants.KEY_7, HidConstants.MOD_LSHIFT)
            '*' -> KeyStroke(HidConstants.KEY_8, HidConstants.MOD_LSHIFT)
            '(' -> KeyStroke(HidConstants.KEY_9, HidConstants.MOD_LSHIFT)
            ')' -> KeyStroke(HidConstants.KEY_0, HidConstants.MOD_LSHIFT)
            ' ' -> KeyStroke(HidConstants.KEY_SPACE)
            '\n' -> KeyStroke(HidConstants.KEY_ENTER)
            '\t' -> KeyStroke(HidConstants.KEY_TAB)
            '-' -> KeyStroke(HidConstants.KEY_MINUS)
            '_' -> KeyStroke(HidConstants.KEY_MINUS, HidConstants.MOD_LSHIFT)
            '=' -> KeyStroke(HidConstants.KEY_EQUALS)
            '+' -> KeyStroke(HidConstants.KEY_EQUALS, HidConstants.MOD_LSHIFT)
            '[' -> KeyStroke(HidConstants.KEY_LEFT_BRACKET)
            '{' -> KeyStroke(HidConstants.KEY_LEFT_BRACKET, HidConstants.MOD_LSHIFT)
            ']' -> KeyStroke(HidConstants.KEY_RIGHT_BRACKET)
            '}' -> KeyStroke(HidConstants.KEY_RIGHT_BRACKET, HidConstants.MOD_LSHIFT)
            '\\' -> KeyStroke(HidConstants.KEY_BACKSLASH)
            '|' -> KeyStroke(HidConstants.KEY_BACKSLASH, HidConstants.MOD_LSHIFT)
            ';' -> KeyStroke(HidConstants.KEY_SEMICOLON)
            ':' -> KeyStroke(HidConstants.KEY_SEMICOLON, HidConstants.MOD_LSHIFT)
            '\'' -> KeyStroke(HidConstants.KEY_APOSTROPHE)
            '"' -> KeyStroke(HidConstants.KEY_APOSTROPHE, HidConstants.MOD_LSHIFT)
            '`' -> KeyStroke(HidConstants.KEY_GRAVE)
            '~' -> KeyStroke(HidConstants.KEY_GRAVE, HidConstants.MOD_LSHIFT)
            ',' -> KeyStroke(HidConstants.KEY_COMMA)
            '<' -> KeyStroke(HidConstants.KEY_COMMA, HidConstants.MOD_LSHIFT)
            '.' -> KeyStroke(HidConstants.KEY_PERIOD)
            '>' -> KeyStroke(HidConstants.KEY_PERIOD, HidConstants.MOD_LSHIFT)
            '/' -> KeyStroke(HidConstants.KEY_SLASH)
            '?' -> KeyStroke(HidConstants.KEY_SLASH, HidConstants.MOD_LSHIFT)
            else -> null
        }
    }
}
