package com.starchord.app.core.text

import java.nio.ByteBuffer
import java.nio.CharBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets

/**
 * Systematic, high-precision automatic repair for legacy East Asian MP3 ID3v1/ID3v2.3 tag mojibake.
 *
 * Handles all common corruption families without needing per-track workarounds:
 * 1. UTF-8 bytes misread as ISO-8859-1 / Windows-1252 (e.g. `å¨æ°ä¼¦` -> `周杰伦`)
 * 2. GBK / GB18030 bytes misread as ISO-8859-1 / Windows-1252 — Simplified, Traditional, and mixed
 *    Chinese+Japanese Kana (e.g. `ÑÌ»¨Ò×Àä` -> `烟花易冷`, `Áµ°®¥µ©`¥\u00AD¥å¥ì©`¥·¥ç¥ó` -> `恋爱サーキュレーション`)
 * 3. Big5 bytes misread as ISO-8859-1 / Windows-1252 (classic HK/TW MP3 tags, e.g. `©P³Ç­Û` -> `周杰倫`)
 * 4. Shift-JIS bytes misread as ISO-8859-1 / Windows-1252 (classic J-Pop/Anime MP3 tags, e.g. `残酷な天使のテーゼ`)
 * 5. EUC-KR / CP949 fallback when GB18030/Big5/Shift-JIS fail
 * 6. UTF-8 bytes misread as GBK/GB18030 and re-saved as UTF-8 (e.g. `鐑熻姳鏄撳喎` -> `烟花易冷`)
 * 7. Segment-level repair so mixed strings like `【HD】ÑÌ»¨Ò×Àä` or `周杰伦 - ÑÌ»¨Ò×Àä` are repaired cleanly
 *
 * Strictly validates byte zones, script categories, and double-byte pairing so genuine UTF-8 CJK/Kana/Hangul
 * and European Latin diacritics (`Café`, `Björk`, `Édith Piaf`, `Céline Dion`, `Über`, `Naïve`, `薛之谦`)
 * are never altered.
 */
object MojibakeRepair {

    private val gb18030: Charset = Charset.forName("GB18030")
    private val big5: Charset = Charset.forName("Big5")
    private val shiftJis: Charset = Charset.forName("Shift_JIS")
    private val korean: Charset = runCatching { Charset.forName("x-windows-949") }
        .getOrElse { Charset.forName("EUC-KR") }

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

        // Fast path: pure ASCII
        var hasNonAscii = false
        for (ch in raw) {
            if (ch.code >= 0x80) {
                hasNonAscii = true
                break
            }
        }
        if (!hasNonAscii) return raw

        // Step A: Segment-based single-byte mojibake repair (preserves already-valid Unicode outside each run)
        val afterSingleByte = repairSingleByteRuns(raw)

        // Step B: Double-encoded UTF-8-misread-as-GBK repair (e.g. `鐑熻姳鏄撳喎` -> `烟花易冷`)
        return repairUtf8MisreadAsGbkRuns(afterSingleByte)
    }

    private fun isSingleByteRepresentable(ch: Char): Boolean {
        return ch.code <= 0xFF || ch in cp1252ToByte
    }

    private fun repairSingleByteRuns(input: String): String {
        // Fast check: if the entire string is single-byte representable, avoid StringBuilder allocation when unchanged
        if (input.all(::isSingleByteRepresentable)) {
            return repairSingleByteSegment(input)
        }

        val out = StringBuilder(input.length)
        var changed = false
        var i = 0
        while (i < input.length) {
            if (!isSingleByteRepresentable(input[i])) {
                out.append(input[i])
                i++
                continue
            }
            val start = i
            var highCount = 0
            while (i < input.length && isSingleByteRepresentable(input[i])) {
                if (input[i].code >= 0x80) highCount++
                i++
            }
            val segment = input.substring(start, i)
            if (highCount >= 2) {
                val fixed = repairSingleByteSegment(segment)
                if (fixed != segment) changed = true
                out.append(fixed)
            } else {
                out.append(segment)
            }
        }
        return if (changed) out.toString() else input
    }

    private fun repairSingleByteSegment(segment: String): String {
        if (segment.length < 2) return segment

        val bytes = ByteArray(segment.length)
        var highByteCount = 0
        for (i in segment.indices) {
            val ch = segment[i]
            val b = when {
                ch.code <= 0xFF -> ch.code
                else -> cp1252ToByte[ch] ?: return segment
            }
            if (b >= 0x80) highByteCount++
            bytes[i] = b.toByte()
        }
        if (highByteCount < 2) return segment

        // 1. Try strict UTF-8 first (3-byte East Asian UTF-8 sequences are structurally unambiguous)
        decodeIfValidEastAsian(bytes, StandardCharsets.UTF_8, segment, minCharsRatioBytes = 3, highByteCount = highByteCount)
            ?.let { return it }

        // 2. Require at least one valid East Asian double-byte pair so European Latin-1 diacritics
        //    (isolated single high bytes like Café, Björk, Édith Piaf, Crée, Noël) are never touched.
        if (countAdjacentDoubleBytePairs(bytes) == 0) return segment

        // 3. Score GB18030 vs Big5 vs Shift-JIS using native byte-zone & script naturalness
        val gbCandidate = decodeIfValidEastAsian(bytes, gb18030, segment, minCharsRatioBytes = 2, highByteCount = highByteCount)
        val big5Candidate = decodeIfValidEastAsian(bytes, big5, segment, minCharsRatioBytes = 2, highByteCount = highByteCount)
        val sjisCandidate = decodeIfValidEastAsian(bytes, shiftJis, segment, minCharsRatioBytes = 2, highByteCount = highByteCount)

        val gbScore = if (gbCandidate != null) scoreGb18030(bytes) else Int.MIN_VALUE
        val big5Score = if (big5Candidate != null) scoreBig5(bytes) else Int.MIN_VALUE
        val sjisScore = if (sjisCandidate != null) scoreShiftJis(sjisCandidate) else Int.MIN_VALUE

        var bestText: String? = null
        var bestScore = 0
        if (gbCandidate != null && gbScore > bestScore) {
            bestText = gbCandidate
            bestScore = gbScore
        }
        if (big5Candidate != null && big5Score > bestScore) {
            bestText = big5Candidate
            bestScore = big5Score
        }
        if (sjisCandidate != null && sjisScore > bestScore) {
            bestText = sjisCandidate
            bestScore = sjisScore
        }
        if (bestText != null) return bestText

        // 4. Korean EUC-KR / CP949 fallback (only when GB18030 / Big5 / Shift-JIS all failed or scored <= 0,
        //    so Hangul byte overlap with GB2312 never hijacks valid Chinese titles)
        val krCandidate = decodeIfValidEastAsian(bytes, korean, segment, minCharsRatioBytes = 2, highByteCount = highByteCount)
        if (krCandidate != null && krCandidate.any { it.code in 0xAC00..0xD7AF }) {
            return krCandidate
        }

        return segment
    }

    /**
     * Repairs double-encoded UTF-8-misread-as-GBK segments (e.g. `鐑熻姳鏄撳喎` -> `烟花易冷`).
     * Genuine Chinese text encoded in GBK almost never forms valid 3-byte East Asian UTF-8 sequences;
     * we strictly require roundtrip encoding via GB18030, strict UTF-8 decoding with length shrinkage,
     * and 100% valid East Asian script/punctuation output.
     */
    private fun repairUtf8MisreadAsGbkRuns(input: String): String {
        val out = StringBuilder(input.length)
        var changed = false
        var i = 0
        while (i < input.length) {
            if (!isCjkIdeograph(input[i])) {
                out.append(input[i])
                i++
                continue
            }
            val start = i
            while (i < input.length && (isCjkIdeograph(input[i]) || isAllowedEastAsianPunctuation(input[i]))) {
                i++
            }
            val run = input.substring(start, i)
            val fixed = tryRepairUtf8AsGbkSegment(run)
            if (fixed != null && fixed != run) {
                changed = true
                out.append(fixed)
            } else {
                out.append(run)
            }
        }
        return if (changed) out.toString() else input
    }

    private fun tryRepairUtf8AsGbkSegment(run: String): String? {
        // Need at least 3 CJK chars (6 bytes -> 2 UTF-8 East Asian chars) to make accidental collision vanishingly unlikely
        if (run.length < 3) return null
        val bytes = try {
            val encoder = gb18030.newEncoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
            val buf = encoder.encode(CharBuffer.wrap(run))
            ByteArray(buf.remaining()).also { buf.get(it) }
        } catch (_: Throwable) {
            return null
        }

        val decoded = try {
            val decoder = StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
            decoder.decode(ByteBuffer.wrap(bytes)).toString()
        } catch (_: Throwable) {
            return null
        }

        if (decoded.length >= run.length || decoded.length < 2) return null

        var scriptCount = 0
        for (ch in decoded) {
            if (ch.code < 0x80) return null
            when {
                isEastAsianScript(ch) -> scriptCount++
                isAllowedEastAsianPunctuation(ch) -> Unit
                else -> return null
            }
        }
        return if (scriptCount >= 2) decoded else null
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
            val isGbLevel1OrKana = (b0 in 0xB0..0xD7 && b1 in 0xA1..0xFE) ||
                ((b0 == 0xA4 || b0 == 0xA5) && b1 in 0xA1..0xFE) ||
                (b0 == 0xA9 && b1 == 0x60)
            val isGbLevel2OrPunct = (b0 in 0xD8..0xF7 && b1 in 0xA1..0xFE) ||
                (b0 in 0xA1..0xA3 && b1 in 0xA1..0xFE)
            score += when {
                isGbLevel1OrKana -> 4
                isGbLevel2OrPunct -> 2
                else -> -1
            }
            idx += 2
        }
        return score
    }

    private fun scoreBig5(bytes: ByteArray): Int {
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
            score += when {
                b0 in 0xA4..0xC6 && b1 in 0x40..0x7E -> 4 // Distinctively Big5 Level-1 (never GB2312)
                b0 in 0xA4..0xC6 && b1 in 0xA1..0xFE -> 3 // Big5 Level-1
                b0 in 0xA1..0xA3 && (b1 in 0x40..0x7E || b1 in 0xA1..0xFE) -> 2 // Big5 punctuation
                else -> -1 // Big5 Level-2 rare zone
            }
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
            val isGbOrKrPair = b0 in 0x81..0xFE && b1 in 0xA1..0xFE
            val isBig5Pair = b0 in 0xA1..0xF9 && (b1 in 0x40..0x7E || b1 in 0xA1..0xFE)
            val isSjisPair = (b0 in 0x81..0x9F || b0 in 0xE0..0xFC) && (b1 in 0x80..0xFC && b1 != 0x7F)
            if (isGbOrKrPair || isBig5Pair || isSjisPair) {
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

    private fun isCjkIdeograph(ch: Char): Boolean {
        val c = ch.code
        return c in 0x4E00..0x9FFF || c in 0x3400..0x4DBF
    }

    private fun isEastAsianScript(ch: Char): Boolean {
        val c = ch.code
        return isCjkIdeograph(ch) ||
            c in 0x3040..0x309F || // Japanese Hiragana
            c in 0x30A0..0x30FF || // Japanese Katakana (includes ー U+30FC, ・ U+30FB)
            c in 0xAC00..0xD7AF    // Korean Hangul Syllables
    }

    private fun isAllowedEastAsianPunctuation(ch: Char): Boolean {
        val c = ch.code
        return c in 0x3000..0x303F || // CJK Symbols and Punctuation (、。〈〉《》「」【】〜)
            c in 0xFF00..0xFFEF ||    // Fullwidth ASCII & punctuation (，。！？（）～) & halfwidth kana
            ch == '‐' || ch == '–' || ch == '—' || ch == '…' || ch == '·' ||
            ch == '‘' || ch == '’' || ch == '“' || ch == '”' ||
            ch == '°' || ch == '×' || ch == '÷' || ch == '±' ||
            ch == '☆' || ch == '★' || ch == '♪' || ch == '♫' || ch == '♡' || ch == '♥'
    }
}
