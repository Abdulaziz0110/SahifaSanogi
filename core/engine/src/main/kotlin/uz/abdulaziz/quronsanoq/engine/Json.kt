package uz.abdulaziz.quronsanoq.engine

/**
 * Zaxira fayllari uchun kichik, tashqi kutubxonasiz JSON o'quvchi/yozuvchi.
 * Faqat butun sonlarni qo'llaydi (zaxira formatida kasr son yo'q).
 */
class JsonFormatException(message: String) : Exception(message)

sealed class JsonValue {
    data class Obj(val fields: Map<String, JsonValue>) : JsonValue()
    data class Arr(val items: List<JsonValue>) : JsonValue()
    data class Str(val value: String) : JsonValue()
    data class Num(val value: Long) : JsonValue()
    data class Bool(val value: Boolean) : JsonValue()
    data object Null : JsonValue()
}

object Json {

    fun parse(text: String): JsonValue {
        val p = Parser(text)
        p.skipWs()
        val v = p.readValue()
        p.skipWs()
        if (!p.atEnd()) throw JsonFormatException("Ortiqcha belgilar: ${p.pos}")
        return v
    }

    fun write(value: JsonValue): String {
        val sb = StringBuilder()
        writeTo(sb, value)
        return sb.toString()
    }

    private fun writeTo(sb: StringBuilder, value: JsonValue) {
        when (value) {
            is JsonValue.Obj -> {
                sb.append('{')
                var first = true
                for ((k, v) in value.fields) {
                    if (!first) sb.append(',')
                    first = false
                    writeString(sb, k)
                    sb.append(':')
                    writeTo(sb, v)
                }
                sb.append('}')
            }
            is JsonValue.Arr -> {
                sb.append('[')
                value.items.forEachIndexed { i, v ->
                    if (i > 0) sb.append(',')
                    writeTo(sb, v)
                }
                sb.append(']')
            }
            is JsonValue.Str -> writeString(sb, value.value)
            is JsonValue.Num -> sb.append(value.value)
            is JsonValue.Bool -> sb.append(if (value.value) "true" else "false")
            JsonValue.Null -> sb.append("null")
        }
    }

    private fun writeString(sb: StringBuilder, s: String) {
        sb.append('"')
        for (c in s) {
            when (c) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> if (c.code < 0x20) {
                    sb.append("\\u")
                    val hex = Integer.toHexString(c.code)
                    for (i in hex.length until 4) sb.append('0')
                    sb.append(hex)
                } else {
                    sb.append(c)
                }
            }
        }
        sb.append('"')
    }

    private class Parser(val s: String) {
        var pos = 0

        fun atEnd() = pos >= s.length

        fun skipWs() {
            while (pos < s.length && (s[pos] == ' ' || s[pos] == '\n' || s[pos] == '\r' || s[pos] == '\t')) pos++
        }

        fun readValue(): JsonValue {
            if (atEnd()) throw JsonFormatException("Kutilmagan oxir")
            return when (val c = s[pos]) {
                '{' -> readObject()
                '[' -> readArray()
                '"' -> JsonValue.Str(readString())
                't' -> { expectWord("true"); JsonValue.Bool(true) }
                'f' -> { expectWord("false"); JsonValue.Bool(false) }
                'n' -> { expectWord("null"); JsonValue.Null }
                else -> if (c == '-' || c in '0'..'9') readNumber() else throw JsonFormatException("Noto'g'ri belgi: $pos")
            }
        }

        private fun expectWord(w: String) {
            if (!s.startsWith(w, pos)) throw JsonFormatException("Kutilgan: $w")
            pos += w.length
        }

        private fun readObject(): JsonValue {
            pos++
            val map = LinkedHashMap<String, JsonValue>()
            skipWs()
            if (pos < s.length && s[pos] == '}') { pos++; return JsonValue.Obj(map) }
            while (true) {
                skipWs()
                if (atEnd() || s[pos] != '"') throw JsonFormatException("Kalit kutilgan: $pos")
                val key = readString()
                skipWs()
                if (atEnd() || s[pos] != ':') throw JsonFormatException("':' kutilgan: $pos")
                pos++
                skipWs()
                map[key] = readValue()
                skipWs()
                if (atEnd()) throw JsonFormatException("Obyekt yopilmagan")
                when (s[pos]) {
                    ',' -> pos++
                    '}' -> { pos++; return JsonValue.Obj(map) }
                    else -> throw JsonFormatException("',' yoki '}' kutilgan: $pos")
                }
            }
        }

        private fun readArray(): JsonValue {
            pos++
            val list = ArrayList<JsonValue>()
            skipWs()
            if (pos < s.length && s[pos] == ']') { pos++; return JsonValue.Arr(list) }
            while (true) {
                skipWs()
                list.add(readValue())
                skipWs()
                if (atEnd()) throw JsonFormatException("Massiv yopilmagan")
                when (s[pos]) {
                    ',' -> pos++
                    ']' -> { pos++; return JsonValue.Arr(list) }
                    else -> throw JsonFormatException("',' yoki ']' kutilgan: $pos")
                }
            }
        }

        private fun readString(): String {
            pos++
            val sb = StringBuilder()
            while (true) {
                if (atEnd()) throw JsonFormatException("Satr yopilmagan")
                val c = s[pos++]
                when (c) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (atEnd()) throw JsonFormatException("Noto'g'ri escape")
                        when (val e = s[pos++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (pos + 4 > s.length) throw JsonFormatException("Noto'g'ri \\u")
                                val code = s.substring(pos, pos + 4).toIntOrNull(16)
                                    ?: throw JsonFormatException("Noto'g'ri \\u")
                                sb.append(code.toChar())
                                pos += 4
                            }
                            else -> throw JsonFormatException("Noma'lum escape: $e")
                        }
                    }
                    else -> sb.append(c)
                }
            }
        }

        private fun readNumber(): JsonValue {
            val start = pos
            if (s[pos] == '-') pos++
            while (pos < s.length && s[pos] in '0'..'9') pos++
            if (pos < s.length && (s[pos] == '.' || s[pos] == 'e' || s[pos] == 'E')) {
                throw JsonFormatException("Kasr son qo'llanmaydi: $start")
            }
            val v = s.substring(start, pos).toLongOrNull() ?: throw JsonFormatException("Noto'g'ri son: $start")
            return JsonValue.Num(v)
        }
    }
}
