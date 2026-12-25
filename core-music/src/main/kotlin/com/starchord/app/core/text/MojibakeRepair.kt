package com.starchord.app.core.text

import java.nio.ByteBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets

/**
 * High-precision automatic repair for legacy East Asian MP3 ID3v1/ID3v2.3 tags that stored
 * UTF-8, GBK/GB18030, or Shift-JIS bytes inside ISO-8859-1 (or Windows-1252) text frames — e.g.:
 *   `ÑÌ»¨Ò×Àä` -> `烟花易冷`
 *   `ÖÜ½ÜÂ×`   -> `周杰伦`
 *   `Áµ°®¥µ©`¥\u00AD¥å¥ì©`¥·¥ç¥ó` -> `恋爱サーキュレーション`
 *
 * Strictly validates byte pairing, script categories (CJK ideographs, Japanese Hiragana/Katakana,
 * Korean Hangul, CJK punctuation), and GB2312-vs-Shift-JIS zone scoring so genuine European
 * Latin-1 diacritics (`Café`, `Björk`, `Édith Piaf`, `Céline Dion`, `Über`, `Naïve`)
 * are never altered and GB18030 vs Shift-JIS overlap is cleanly disambiguated.
 */
object MojibakeRepair {

    private val gb18030: Charset = Charset.forName("GB18030")
    private val shiftJis: Charset = Charset.forName("Shift_JIS")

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

        // Fast path: pure ASCII or already contains decoded East Asian scripts
        var hasHighChar = false
        for (ch in raw) {
            if (isEastAsianScript(ch)) return raw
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

        // 1. Try strict UTF-8 first (3-byte East Asian UTF-8 sequences are structurally unambiguous)
        decodeIfValidEastAsian(bytes, StandardCharsets.UTF_8, raw, minCharsRatioBytes = 3, highByteCount = highByteCount)
            ?.let { return it }

        // 2. Require at least one adjacent double-byte pair for legacy encodings (GB18030 / Shift-JIS),
        //    ruling out European words whose diacritics are isolated single bytes (e.g. Café, Björk, crée, Été).
        if (countAdjacentDoubleBytePairs(bytes) == 0) return raw

        // 3. Score GB18030 vs Shift-JIS candidates so Shift-JIS Japanese tags aren't misread as rare GBK extension Hanzi
        val gbCandidate = decodeIfValidEastAsian(bytes, gb18030, raw, minCharsRatioBytes = 2, highByteCount = highByteCount)
        val sjisCandidate = decodeIfValidEastAsian(bytes, shiftJis, raw, minCharsRatioBytes = 2, highByteCount = highByteCount)

        val gbScore = if (gbCandidate != null) scoreGb18030(bytes) else Int.MIN_VALUE
        val sjisScore = if (sjisCandidate != null) scoreShiftJis(sjisCandidate) else Int.MIN_VALUE

        return when {
            gbCandidate != null && sjisCandidate != null -> {
                when {
                    sjisScore > gbScore && sjisScore > 0 -> sjisCandidate
                    gbScore > 0 -> gbCandidate
                    sjisScore > 0 -> sjisCandidate
                    else -> raw
                }
            }
            gbCandidate != null && gbScore > 0 -> gbCandidate
            sjisCandidate != null && sjisScore > 0 -> sjisCandidate
            else -> raw
        }
    }

    private fun scoreGb18030(bytes: ByteArray): Int {
        var score = 0
        var idx = 0
        while (idx < bytes.size) {
            val b0 = bytes[idx].toInt() and 0xFF
            if (b0 < 0x80) {
                idx++
                continue
            }
            if (idx + 1 >= bytes.size) break
            val b1 = bytes[idx + 1].toInt() and 0xFF
            val isGb2312Common = (b0 in 0xA1..0xF7 && b1 in 0xA1..0xFE) || (b0 == 0xA9 && b1 == 0x60)
            score += if (isGb2312Common) 3 else -1
            idx += 2
        }
        return score
    }

    private fun scoreShiftJis(decoded: String): Int {
        var score = 0
        for (ch in decoded) {
            val c = ch.code
            when {
                c in 0x3040..0x30FF -> score += 4 // Fullwidth Hiragana / Katakana / ー
                c in 0x4E00..0x9FFF -> score += 2 // Kanji
                c in 0xFF61..0xFF9F -> score -= 4 // Halfwidth Katakana (typical GB2312-as-SJIS artifact)
            }
        }
        return score
    }

    private fun countAdjacentDoubleBytePairs(bytes: ByteArray): Int {
        var pairs = 0
        var idx = 0
        while (idx < bytes.size - 1) {
            val b0 = bytes[idx].toInt() and 0xFF
            val b1 = bytes[idx + 1].toInt() and 0xFF
            val isGbPair = b0 in 0x81..0xFE && b1 in 0xA1..0xFE
            val isSjisPair = (b0 in 0x81..0x9F || b0 in 0xE0..0xFC) && (b1 in 0x80..0xFC && b1 != 0x7F)
            if (isGbPair || isSjisPair) {
                pairs++
                idx += 2
            } else {
                idx++
            }
        }
        return pairs
    }

    private fun decodeIfValidEastAsian(
        bytes: ByteArray,
        charset: Charset,
        raw: String,
        minCharsRatioBytes: Int,
        highByteCount: Int
    ): String? {
        val decoded = try {
            val decoder = charset.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
            decoder.decode(ByteBuffer.wrap(bytes)).toString()
        } catch (_: Throwable) {
            return null
        }

        if (decoded.isEmpty() || decoded == raw) return null

        var scriptCount = 0
        var punctCount = 0
        for (ch in decoded) {
            val code = ch.code
            if (code < 0x80) {
                if (code < 0x20 && ch != '\n' && ch != '\r' && ch != '\t') return null
                continue
            }
            when {
                isEastAsianScript(ch) -> scriptCount++
                isAllowedEastAsianPunctuation(ch) -> punctCount++
                else -> return null
            }
        }

        if (scriptCount == 0) return null
        val decodedNonAscii = scriptCount + punctCount
        if (decodedNonAscii * minCharsRatioBytes < highByteCount) return null
        return decoded
    }

    private fun isEastAsianScript(ch: Char): Boolean {
        val c = ch.code
        return c in 0x4E00..0x9FFF || // CJK Unified Ideographs
            c in 0x3400..0x4DBF ||    // CJK Extension A
            c in 0x3040..0x309F ||    // Japanese Hiragana
            c in 0x30A0..0x30FF ||    // Japanese Katakana (includes ー U+30FC, ・ U+30FB)
            c in 0xAC00..0xD7AF       // Korean Hangul Syllables
    }

    private fun isAllowedEastAsianPunctuation(ch: Char): Boolean {
        val c = ch.code
        return c in 0x3000..0x303F || // CJK Symbols and Punctuation (、。〈〉《》「」【】〜)
            c in 0xFF00..0xFFEF ||    // Fullwidth ASCII & punctuation (，。！？（）～) & halfwidth kana
            ch == '‐' || ch == '–' || ch == '—' || ch == '…' || ch == '·' ||
            ch == '‘' || ch == '’' || ch == '“' || ch == '”' ||
            ch == '☆' || ch == '★' || ch == '♪' || ch == '♫' || ch == '♡' || ch == '♥'
    }
}
