package dev.kbd01.ime.mods

/**
 * Pure-Kotlin strict JSON parser & pretty-printer with 1-based line reporting.
 * Zero org.json / Android dependency so unit tests and the in-app live JSON editor behave identically.
 */
sealed class JsonValue(open val line: Int) {
    data class JObj(val entries: LinkedHashMap<String, JsonValue>, override val line: Int) : JsonValue(line)
    data class JArr(val items: List<JsonValue>, override val line: Int) : JsonValue(line)
    data class JStr(val value: String, override val line: Int) : JsonValue(line)
    data class JNum(val value: Double, override val line: Int) : JsonValue(line)
    data class JBool(val value: Boolean, override val line: Int) : JsonValue(line)
    data class JNull(override val line: Int) : JsonValue(line)
}

class JsonSyntaxException(val line: Int, override val message: String) : Exception("L$line: $message")

object StrictJson {
    fun parse(input: String): JsonValue = Parser(input).parseRoot()

    fun stringify(value: Any?, indent: Int = 0): String {
        val pad = "  ".repeat(indent)
        val childPad = "  ".repeat(indent + 1)
        return when (value) {
            null -> "null"
            is Boolean -> value.toString()
            is Int, is Long -> value.toString()
            is Float -> {
                if (value % 1f == 0f) value.toInt().toString() else "%.2f".format(java.util.Locale.US, value).trimEnd('0').trimEnd('.')
            }
            is Double -> {
                if (value % 1.0 == 0.0) value.toLong().toString() else "%.3f".format(java.util.Locale.US, value).trimEnd('0').trimEnd('.')
            }
            is String -> escapeString(value)
            is Map<*, *> -> {
                if (value.isEmpty()) "{}"
                else buildString {
                    append("{\n")
                    val it = value.entries.iterator()
                    while (it.hasNext()) {
                        val (k, v) = it.next()
                        append(childPad).append(escapeString(k.toString())).append(": ").append(stringify(v, indent + 1))
                        if (it.hasNext()) append(",")
                        append("\n")
                    }
                    append(pad).append("}")
                }
            }
            is Iterable<*> -> {
                val list = value.toList()
                if (list.isEmpty()) "[]"
                else buildString {
                    append("[\n")
                    list.forEachIndexed { i, item ->
                        append(childPad).append(stringify(item, indent + 1))
                        if (i < list.lastIndex) append(",")
                        append("\n")
                    }
                    append(pad).append("]")
                }
            }
            else -> escapeString(value.toString())
        }
    }

    private fun escapeString(s: String): String = buildString(s.length + 2) {
        append('"')
        for (c in s) {
            when (c) {
                '"' -> append("\\\"")
                '\\' -> append("\\\\")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                '\b' -> append("\\b")
                '\u000C' -> append("\\f")
                else -> if (c.code < 0x20) append("\\u%04x".format(c.code)) else append(c)
            }
        }
        append('"')
    }

    private class Parser(private val src: String) {
        private var pos = 0
        private var line = 1

        fun parseRoot(): JsonValue {
            skipWs()
            if (pos >= src.length) throw JsonSyntaxException(line, "Empty JSON input")
            val v = parseValue()
            skipWs()
            if (pos < src.length) throw JsonSyntaxException(line, "Unexpected trailing character '${src[pos]}'")
            return v
        }

        private fun parseValue(): JsonValue {
            skipWs()
            if (pos >= src.length) throw JsonSyntaxException(line, "Unexpected end of input")
            return when (val ch = src[pos]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> JsonValue.JStr(parseString(), line)
                't' -> parseLiteral("true", JsonValue.JBool(true, line))
                'f' -> parseLiteral("false", JsonValue.JBool(false, line))
                'n' -> parseLiteral("null", JsonValue.JNull(line))
                '-', in '0'..'9' -> parseNumber()
                else -> throw JsonSyntaxException(line, "Unexpected character '$ch'")
            }
        }

        private fun parseObject(): JsonValue.JObj {
            val startLine = line
            pos++ // '{'
            val map = LinkedHashMap<String, JsonValue>()
            skipWs()
            if (peek() == '}') {
                pos++
                return JsonValue.JObj(map, startLine)
            }
            while (true) {
                skipWs()
                if (peek() != '"') throw JsonSyntaxException(line, "Expected string key in object")
                val key = parseString()
                skipWs()
                if (peek() != ':') throw JsonSyntaxException(line, "Expected ':' after key '$key'")
                pos++
                val value = parseValue()
                map[key] = value
                skipWs()
                when (peek()) {
                    ',' -> pos++
                    '}' -> {
                        pos++
                        return JsonValue.JObj(map, startLine)
                    }
                    else -> throw JsonSyntaxException(line, "Expected ',' or '}' in object")
                }
            }
        }

        private fun parseArray(): JsonValue.JArr {
            val startLine = line
            pos++ // '['
            val list = ArrayList<JsonValue>()
            skipWs()
            if (peek() == ']') {
                pos++
                return JsonValue.JArr(list, startLine)
            }
            while (true) {
                list.add(parseValue())
                skipWs()
                when (peek()) {
                    ',' -> pos++
                    ']' -> {
                        pos++
                        return JsonValue.JArr(list, startLine)
                    }
                    else -> throw JsonSyntaxException(line, "Expected ',' or ']' in array")
                }
            }
        }

        private fun parseString(): String {
            val startLine = line
            pos++ // '"'
            val sb = StringBuilder()
            while (pos < src.length) {
                val c = src[pos++]
                when (c) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (pos >= src.length) throw JsonSyntaxException(line, "Unterminated escape")
                        when (val esc = src[pos++]) {
                            '"', '\\', '/' -> sb.append(esc)
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'u' -> {
                                if (pos + 4 > src.length) throw JsonSyntaxException(line, "Incomplete unicode escape")
                                val hex = src.substring(pos, pos + 4)
                                pos += 4
                                val code = hex.toIntOrNull(16)
                                    ?: throw JsonSyntaxException(line, "Invalid unicode escape '\\u$hex'")
                                sb.append(code.toChar())
                            }
                            else -> throw JsonSyntaxException(line, "Unknown escape '\\$esc'")
                        }
                    }
                    '\n' -> throw JsonSyntaxException(startLine, "Unescaped newline in string")
                    else -> sb.append(c)
                }
            }
            throw JsonSyntaxException(startLine, "Unterminated string literal")
        }

        private fun parseNumber(): JsonValue.JNum {
            val startLine = line
            val start = pos
            if (peek() == '-') pos++
            if (pos >= src.length || !src[pos].isDigit()) throw JsonSyntaxException(line, "Invalid number")
            while (pos < src.length && src[pos].isDigit()) pos++
            if (peek() == '.') {
                pos++
                if (pos >= src.length || !src[pos].isDigit()) throw JsonSyntaxException(line, "Invalid fractional number")
                while (pos < src.length && src[pos].isDigit()) pos++
            }
            if (peek() == 'e' || peek() == 'E') {
                pos++
                if (peek() == '+' || peek() == '-') pos++
                if (pos >= src.length || !src[pos].isDigit()) throw JsonSyntaxException(line, "Invalid exponent")
                while (pos < src.length && src[pos].isDigit()) pos++
            }
            val num = src.substring(start, pos).toDoubleOrNull()
                ?: throw JsonSyntaxException(startLine, "Malformed number")
            return JsonValue.JNum(num, startLine)
        }

        private fun parseLiteral(lit: String, value: JsonValue): JsonValue {
            if (src.startsWith(lit, pos)) {
                pos += lit.length
                return value
            }
            throw JsonSyntaxException(line, "Expected '$lit'")
        }

        private fun peek(): Char = if (pos < src.length) src[pos] else '\u0000'

        private fun skipWs() {
            while (pos < src.length) {
                when (src[pos]) {
                    ' ', '\t', '\r' -> pos++
                    '\n' -> {
                        line++
                        pos++
                    }
                    else -> return
                }
            }
        }
    }
}
