package com.starchord.app.core.text

import java.nio.ByteBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction

/**
 * High-precision automatic repair for legacy Chinese MP3 ID3v1/ID3v2.3 tags that stored
 * GBK/GB18030 bytes inside ISO-8859-1 (or Windows-1252) text frames — e.g.:
 *   `ÑÌ»¨Ò×Àä` -> `烟花易冷`
 *   `ÖÜ½ÜÂ×`   -> `周杰伦`
 *   `¿çÊ±´ú`   -> `跨时代`
 *
 * Strictly validates byte pairing and decoded character categories so genuine European
 * Latin-1 diacritics (`Café`, `Björk`, `Édith Piaf`, `Céline Dion`, `Über`, `Naïve`)
 * are never altered.
 */
object MojibakeRepair {

    private val gb18030: Charset = Charset.forName("GB18030")

    // Reverse map for Windows-1252 0x80..0x9F characters in case an upstream parser mapped raw bytes via CP1252
    private val cp1252ToByte: Map<Char, Int> = mapOf(
        '\u20AC' to 0x80, '\u201A' to 0x82, '\u0192' to 0x83, '\u201E' to 0x84,
        '\u2026' to 0x85, '\u2020' to 0x86, '\u2021' to 0x87, '\u02C6' to 0x88,
        '\u2030' to 0x89, '\u0160' to 0x8A, '\u2039' to 0x8B, '\u0152' to 0x8C,
        '\u017D' to 0x8E, '\u2018' to 0x91, '\u2019' to 0x92, '\u201C' to 0x93,
        '\u201D' to 0x94, '\u2022' to 0x95, '\u2013' to 0x96, '\u2014' to 0x97,
        '\u02DC' to 0x98, '\u2122' to 0x99, '\u0161' to 0x9A, '\u203A' to 0x9B,
        '\u0153' to 0x9C, '\u017E' to 0x9E, '\u0178' to 0x9F
    )

    fun fixGbkMojibake(raw: String): String {
        if (raw.length < 2) return raw

        // Fast path: pure ASCII or already contains CJK characters
        var hasHighChar = false
        for (ch in raw) {
            if (isCjkIdeograph(ch)) return raw
            if (ch.code >= 0x80) hasHighChar = true
        }
        if (!hasHighChar) return raw

        // Map every char back to its original single byte (ISO-8859-1 or Windows-1252)
        val bytes = ByteArray(raw.length)
        var highByteCount = 0
        for (i in raw.indices) {
            val ch = raw[i]
            val b = when {
                ch.code <= 0xFF -> ch.code
                else -> cp1252ToByte[ch] ?: return raw
            }
            if (b >= 0x80) highByteCount++
            bytes[i] = b.toByte()
        }
        if (highByteCount < 2) return raw

        // Require at least one adjacent high-byte pair (0x81..0xFE followed by 0xA1..0xFE)
        // which rules out European words whose accents are isolated single bytes (e.g. Café, Björk, crée, Été).
        var adjacentHighPairs = 0
        var idx = 0
        while (idx < bytes.size - 1) {
            val b0 = bytes[idx].toInt() and 0xFF
            val b1 = bytes[idx + 1].toInt() and 0xFF
            if (b0 in 0x81..0xFE && b1 in 0xA1..0xFE) {
                adjacentHighPairs++
                idx += 2
            } else {
                idx++
            }
        }
        if (adjacentHighPairs == 0) return raw

        // Decode strictly via GB18030 (malformed bytes abort immediately)
        val decoded = try {
            val decoder = gb18030.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
            decoder.decode(ByteBuffer.wrap(bytes)).toString()
        } catch (_: Throwable) {
            return raw
        }

        if (decoded.isEmpty() || decoded == raw) return raw

        var cjkCount = 0
        var cjkPunctCount = 0
        for (ch in decoded) {
            val code = ch.code
            if (code < 0x80) {
                if (code < 0x20 && ch != '\n' && ch != '\r' && ch != '\t') return raw
                continue
            }
            when {
                isCjkIdeograph(ch) -> cjkCount++
                isAllowedCjkPunctuation(ch) -> cjkPunctCount++
                else -> return raw
            }
        }

        if (cjkCount == 0) return raw
        // Ensure virtually all high bytes paired into valid CJK/punctuation rather than accidental noise
        val decodedDoubleByteChars = cjkCount + cjkPunctCount
        if (decodedDoubleByteChars * 2 < highByteCount) return raw

        return decoded
    }

    private fun isCjkIdeograph(ch: Char): Boolean {
        val c = ch.code
        return c in 0x4E00..0x9FFF || c in 0x3400..0x4DBF
    }

    private fun isAllowedCjkPunctuation(ch: Char): Boolean {
        val c = ch.code
        return c in 0x3000..0x303F || // CJK Symbols and Punctuation (、。〈〉《》「」【】)
            c in 0xFF00..0xFFEF ||    // Fullwidth ASCII & punctuation (，。！？（）)
            ch == '—' || ch == '…' || ch == '·' ||
            ch == '‘' || ch == '’' || ch == '“' || ch == '”'
    }
}
