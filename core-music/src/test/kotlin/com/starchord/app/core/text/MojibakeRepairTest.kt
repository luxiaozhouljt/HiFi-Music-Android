package com.starchord.app.core.text

import org.junit.Assert.assertEquals
import org.junit.Test

class MojibakeRepairTest {

    @Test
    fun `repairs real GBK-in-ISO-8859-1 Chinese MP3 ID3 mojibake accurately`() {
        assertEquals("烟花易冷", MojibakeRepair.fixGbkMojibake("ÑÌ»¨Ò×Àä"))
        assertEquals("周杰伦", MojibakeRepair.fixGbkMojibake("ÖÜ½ÜÂ×"))
        assertEquals("跨时代", MojibakeRepair.fixGbkMojibake("¿çÊ±´ú"))
        assertEquals("周杰伦 - 烟花易冷 (Live)", MojibakeRepair.fixGbkMojibake("ÖÜ½ÜÂ× - ÑÌ»¨Ò×Àä (Live)"))
    }

    @Test
    fun `preserves genuine UTF-8 Chinese, English, and European Latin diacritics untouched`() {
        val validStrings = listOf(
            "烟花易冷",
            "周杰伦",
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
            "Motörhead"
        )
        for (sample in validStrings) {
            assertEquals("Must not alter: $sample", sample, MojibakeRepair.fixGbkMojibake(sample))
        }
    }
}
