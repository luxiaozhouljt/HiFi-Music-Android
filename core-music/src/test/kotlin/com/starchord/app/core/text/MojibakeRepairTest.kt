package com.starchord.app.core.text

import org.junit.Assert.assertEquals
import org.junit.Test
import java.nio.charset.Charset
import java.nio.charset.StandardCharsets

class MojibakeRepairTest {

    @Test
    fun `repairs real GBK-in-ISO-8859-1 Chinese and mixed Japanese MP3 ID3 mojibake accurately`() {
        assertEquals("烟花易冷", MojibakeRepair.fixGbkMojibake("ÑÌ»¨Ò×Àä"))
        assertEquals("周杰伦", MojibakeRepair.fixGbkMojibake("ÖÜ½ÜÂ×"))
        assertEquals("跨时代", MojibakeRepair.fixGbkMojibake("¿çÊ±´ú"))
        assertEquals("周杰伦 - 烟花易冷 (Live)", MojibakeRepair.fixGbkMojibake("ÖÜ½ÜÂ× - ÑÌ»¨Ò×Àä (Live)"))
        // Real case from user's Navidrome catalog: 花泽香菜 - 恋爱サーキュレーション (GBK bytes in Latin-1)
        assertEquals("恋爱サーキュレーション", MojibakeRepair.fixGbkMojibake("Áµ°®¥µ©`¥\u00AD¥å¥ì©`¥·¥ç¥ó"))

        val gb18030 = Charset.forName("GB18030")
        val pureJapanese = "さよならメモリーズ"
        val pureJapaneseMojibake = String(pureJapanese.toByteArray(gb18030), StandardCharsets.ISO_8859_1)
        assertEquals(pureJapanese, MojibakeRepair.fixGbkMojibake(pureJapaneseMojibake))

        for (traditional in listOf("夢醒時分", "周杰倫", "愛你一萬年")) {
            val tradMojibake = String(traditional.toByteArray(gb18030), StandardCharsets.ISO_8859_1)
            assertEquals(traditional, MojibakeRepair.fixGbkMojibake(tradMojibake))
        }
    }

    @Test
    fun `repairs UTF-8 and Shift-JIS mojibake stored inside ISO-8859-1`() {
        val utf8Sample = "恋爱サーキュレーション"
        val utf8Mojibake = String(utf8Sample.toByteArray(StandardCharsets.UTF_8), StandardCharsets.ISO_8859_1)
        assertEquals(utf8Sample, MojibakeRepair.fixGbkMojibake(utf8Mojibake))

        val sjis = Charset.forName("Shift_JIS")
        val sjisSample = "残酷な天使のテーゼ"
        val sjisMojibake = String(sjisSample.toByteArray(sjis), StandardCharsets.ISO_8859_1)
        assertEquals(sjisSample, MojibakeRepair.fixGbkMojibake(sjisMojibake))
    }

    @Test
    fun `preserves genuine UTF-8 East Asian, English, and European Latin diacritics untouched`() {
        val validStrings = listOf(
            "烟花易冷",
            "周杰伦",
            "恋爱サーキュレーション",
            "残酷な天使のテーゼ",
            "Midnight Echo",
            "Café del Mar",
            "Björk",
            "Édith Piaf",
            "Céline Dion",
            "Über alles",
            "Naïve",
            "Résumé",
            "Crée",
            "Été",
            "Aïe",
            "Dvořák",
            "Motörhead",
            "Señorita",
            "Amélie",
            "Chloë",
            "Noël"
        )
        for (sample in validStrings) {
            assertEquals("Must not alter: $sample", sample, MojibakeRepair.fixGbkMojibake(sample))
        }
    }
}
