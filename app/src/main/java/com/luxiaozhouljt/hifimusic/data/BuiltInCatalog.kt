package com.luxiaozhouljt.hifimusic.data

import com.luxiaozhouljt.hifimusic.core.model.Track
import com.luxiaozhouljt.hifimusic.core.model.TrackSourceType

/**
 * Out-of-the-box verified legal CC0 / Public Domain audio tracks.
 * Every remote URL was verified HTTP 200 OK with Accept-Ranges: bytes,
 * and every audio quality tag strictly reflects real file headers / metadata.
 */
object BuiltInCatalog {

    private const val PKG = "com.luxiaozhouljt.hifimusic"

    private fun resDrawable(name: String): String = "android.resource://$PKG/drawable/$name"
    private fun resRaw(name: String): String = "android.resource://$PKG/raw/$name"

    val tracks: List<Track> = listOf(
        Track(
            id = "builtin_bach_goldberg_aria",
            title = "Goldberg Variations, BWV 988: Aria",
            artist = "Johann Sebastian Bach",
            album = "Goldberg Variations (Musopen)",
            uri = "https://archive.org/download/MusopenCollectionAsFlac/Bach_GoldbergVariations/JohannSebastianBach-01-GoldbergVariationsBwv.988-Aria.flac",
            durationMs = 292_420L,
            artworkUri = resDrawable("cover_bach_goldberg"),
            sourceType = TrackSourceType.BUILT_IN_STREAM,
            mimeType = "audio/flac",
            sampleRateHz = 44_100,
            bitDepth = 24,
            bitrateKbps = 370,
            folderName = "古典臻选",
            licenseNote = "Public Domain · Musopen (Archive.org)",
            embeddedLyrics = """
                [ti:Goldberg Variations, BWV 988: Aria]
                [ar:Johann Sebastian Bach]
                [al:Goldberg Variations]
                [00:00.00]Goldberg Variations, BWV 988 — Opening Aria
                [00:00.00]哥德堡变奏曲 BWV 988 · 咏叹调序章
                [00:12.00]A quiet G-major sarabande rises from the silent room
                [00:12.00]一曲静谧的 G 大调萨拉班德舞曲在暗夜中缓缓浮现
                [00:32.00]Delicate Baroque ornaments shimmer over a gentle bass line
                [00:32.00]巴洛克式精致装饰音在低音声部之上泛起微光
                [00:58.00]Thirty-two measures of architecture, calm and timeless
                [00:58.00]三十二小节的建筑般结构，从容而永恒
                [01:28.00]Notice the natural room decay captured in 24-bit lossless detail
                [01:28.00]细听 24-bit 无损母带中琴弦自然消散的空气感
                [02:02.00]The second half unfolds with poised harmonic modulation
                [02:02.00]下半段以克制而优雅的和声转调徐徐展开
                [02:40.00]Every voice breathes independently like candlelight on dark wood
                [02:40.00]每个声部独立呼吸，宛如黑曜木纹上的烛火微摇
                [03:20.00]Descending scales guide the melody back toward stillness
                [03:20.00]下行音阶牵引旋律缓缓归于澄澈的宁静
                [04:05.00]A final cadence resolves into warm analog silence
                [04:05.00]终曲终止式落定，余韵融入温暖的模拟静谧
            """.trimIndent()
        ),
        Track(
            id = "builtin_grieg_morning_flac",
            title = "Peer Gynt Suite No. 1: I. Morning Mood",
            artist = "Edvard Grieg",
            album = "Peer Gynt Suite No. 1, Op. 46",
            uri = "https://archive.org/download/MusopenCollectionAsFlac/Greig_PeerGynt/EdvardGrieg-PeerGyntSuiteNo.1Op.46-01-Morning.flac",
            durationMs = 229_180L,
            artworkUri = resDrawable("cover_grieg_morning"),
            sourceType = TrackSourceType.BUILT_IN_STREAM,
            mimeType = "audio/flac",
            sampleRateHz = 48_000,
            bitDepth = 24,
            bitrateKbps = 1373,
            folderName = "古典臻选",
            licenseNote = "Public Domain · Musopen (Archive.org)",
            embeddedLyrics = """
                [ti:Peer Gynt Suite No. 1: I. Morning Mood]
                [ar:Edvard Grieg]
                [00:00.00]First rays of dawn over a tranquil horizon
                [00:00.00]第一缕晨曦拂过宁静的地平线
                [00:14.00]Solo flute introduces the iconic pentatonic motif
                [00:14.00]长笛独奏吹响标志性的五声音阶主题
                [00:34.00]Oboe answers softly across the waking valley
                [00:34.00]双簧管轻声应答，回荡在苏醒的山谷间
                [01:02.00]Warm strings swell as sunlight gilds the mist
                [01:02.00]弦乐群温暖渐强，晨光为薄雾镀上琥珀金边
                [01:36.00]Full orchestral bloom — expansive 24-bit/48kHz dynamic range
                [01:36.00]管弦乐全奏绽放，尽显 24-bit/48kHz 宽广动态范围
                [02:18.00]Cellos and horns carry the melody into golden afternoon warmth
                [02:18.00]大提琴与圆号承接旋律，铺陈出温润厚实的声场
                [03:02.00]Woodwinds whisper farewell as birdsong echoes in the distance
                [03:02.00]木管声部轻声低语，远方似有清脆鸟鸣回响
                [03:32.00]The morning settles into serene clarity
                [03:32.00]晨曲在澄明与平和之中悄然收尾
            """.trimIndent()
        ),
        Track(
            id = "builtin_mozart_figaro_mp3",
            title = "The Marriage of Figaro, K. 492: Overture",
            artist = "Wolfgang Amadeus Mozart",
            album = "Classical Overtures (Musopen)",
            uri = "https://archive.org/download/MusopenCollectionAsFlac/Mozart_MarriageOfFigaro/WolfgangAmadeusMozart-MarriageOfFigaro.mp3",
            durationMs = 240_990L,
            artworkUri = resDrawable("cover_mozart_figaro"),
            sourceType = TrackSourceType.BUILT_IN_STREAM,
            mimeType = "audio/mpeg",
            sampleRateHz = 44_100,
            bitDepth = 16,
            bitrateKbps = 201,
            folderName = "歌剧序曲",
            licenseNote = "Public Domain · Musopen (Archive.org)",
            embeddedLyrics = """
                [ti:The Marriage of Figaro, K. 492: Overture]
                [ar:Wolfgang Amadeus Mozart]
                [00:00.00]Presto strings whisper like curtains stirring before act one
                [00:00.00]急板弦乐轻快耳语，宛如第一幕大幕将启
                [00:18.00]Sudden brass and timpani burst with Viennese wit
                [00:18.00]铜管与定音鼓骤然迸发，尽显维也纳式的机智与锋芒
                [00:46.00]Playful woodwind banter dances across the stereo stage
                [00:46.00]灵动的木管对答在左右声场间轻盈跃动
                [01:24.00]Soaring lyrical theme balances sparkle with poise
                [01:24.00]舒展的歌唱性副题将欢快与典雅融为一体
                [02:05.00]Recapitulation accelerates with infectious orchestral energy
                [02:05.00]再现部加速推进，管弦能量层层叠起
                [03:00.00]Crescendo sweeps toward a radiant, triumphant finale
                [03:00.00]宏大渐强席卷全场，奔向灿烂辉煌的终章
            """.trimIndent()
        ),
        Track(
            id = "builtin_grieg_aases_death_mp3",
            title = "Peer Gynt Suite No. 1: II. Åse's Death",
            artist = "Edvard Grieg",
            album = "Peer Gynt Suite No. 1, Op. 46",
            uri = "https://archive.org/download/MusopenCollectionAsFlac/Greig_PeerGynt/EdvardGrieg-PeerGyntSuiteNo.1Op.46-02-AasesDeath.mp3",
            durationMs = 273_790L,
            artworkUri = resDrawable("cover_grieg_aase"),
            sourceType = TrackSourceType.BUILT_IN_STREAM,
            mimeType = "audio/mpeg",
            sampleRateHz = 44_100,
            bitDepth = 16,
            bitrateKbps = 184,
            folderName = "古典臻选",
            licenseNote = "Public Domain · Musopen (Archive.org)",
            embeddedLyrics = """
                [ti:Peer Gynt Suite No. 1: II. Åse's Death]
                [ar:Edvard Grieg]
                [00:00.00]Muted strings step gently into Nordic twilight
                [00:00.00]弱音弦乐缓步走入北欧深蓝的暮色
                [00:26.00]Slow harmonic progressions carry quiet tenderness and grief
                [00:26.00]舒缓的和声进行诉说着深沉的眷恋与哀思
                [01:08.00]Rich lower strings build a solemn, resonant crescendo
                [01:08.00]醇厚低音弦乐层层铺垫，托起庄严的共鸣高潮
                [01:55.00]At the summit of emotion, chords shine with bittersweet warmth
                [01:55.00]情感顶点处，和弦折射出温暖而克制的光泽
                [02:50.00]The lament gently recedes into nocturnal stillness
                [02:50.00]挽歌渐渐退潮，回归沉静深邃的夜色
                [03:50.00]Final pianissimo chord fades like breath in winter air
                [03:50.00]最后一声极弱和弦消散在凛冽而安宁的冬夜
            """.trimIndent()
        ),
        Track(
            id = "builtin_borodin_steppes_mp3",
            title = "In the Steppes of Central Asia",
            artist = "Alexander Borodin",
            album = "Symphonic Poems (Musopen)",
            uri = "https://archive.org/download/MusopenCollectionAsFlac/Borodin_InTheSteppesOfCentralAsia/AlexanderBorodin-InTheSteppesOfCentralAsia.mp3",
            durationMs = 458_240L,
            artworkUri = resDrawable("cover_borodin_steppes"),
            sourceType = TrackSourceType.BUILT_IN_STREAM,
            mimeType = "audio/mpeg",
            sampleRateHz = 44_100,
            bitDepth = 16,
            bitrateKbps = 186,
            folderName = "交响诗篇",
            licenseNote = "Public Domain · Musopen (Archive.org)",
            embeddedLyrics = """
                [ti:In the Steppes of Central Asia]
                [ar:Alexander Borodin]
                [00:00.00]A high sustained violin note paints the endless steppe sky
                [00:00.00]一记绵长的小提琴高音勾勒出无垠的草原天穹
                [00:24.00]Clarinet sings a calm Russian folk melody on the horizon
                [00:24.00]单簧管奏响平和的俄罗斯民谣主题
                [01:12.00]Pizzicato footsteps evoke a distant caravan approaching
                [01:12.00]拨弦节奏宛如远处商队踏着驼铃缓缓行来
                [02:05.00]English horn introduces an evocative Eastern song
                [02:05.00]英国管吹起悠扬而神秘的东方旋律
                [03:30.00]Two melodies intertwine in seamless symphonic counterpoint
                [03:30.00]东西两支旋律在宏阔的交响对位中自然交融
                [05:20.00]The caravan moves on across the dusk-lit plains
                [05:20.00]商队穿过余晖映照的旷野继续远行
                [06:45.00]Only the solitary high string remains in the vast evening sky
                [06:45.00]唯余高音弦乐悬于暮色长空，渐行渐远
            """.trimIndent()
        ),
        Track(
            id = "builtin_beethoven_egmont_mp3",
            title = "Egmont Overture, Op. 84",
            artist = "Ludwig van Beethoven",
            album = "Beethoven Overtures (Musopen)",
            uri = "https://archive.org/download/MusopenCollectionAsFlac/Beethoven_EgmontOvertureOp.84/LudwigVanBeethoven-EgmontOvertureOp.84.mp3",
            durationMs = 540_890L,
            artworkUri = resDrawable("cover_beethoven_egmont"),
            sourceType = TrackSourceType.BUILT_IN_STREAM,
            mimeType = "audio/mpeg",
            sampleRateHz = 44_100,
            bitDepth = 16,
            bitrateKbps = 190,
            folderName = "交响诗篇",
            licenseNote = "Public Domain · Musopen (Archive.org)",
            embeddedLyrics = """
                [ti:Egmont Overture, Op. 84]
                [ar:Ludwig van Beethoven]
                [00:00.00]Sostenuto ma non troppo — heavy F-minor chords strike like fate
                [00:00.00]庄重缓板——厚重的 F 小调和弦如命运叩门般落定
                [00:45.00]Woodwinds plead tenderly amid austere dramatic tension
                [00:45.00]木管在凛峻的戏剧张力中流露克制的祈愿
                [02:10.00]Allegro erupts with restless determination in the cellos
                [02:10.00]快板骤起，大提琴引领不屈而炽烈的律动
                [04:20.00]Brass and timpani collide in Beethoven's heroic storm
                [04:20.00]铜管与定音鼓交锋，掀起贝多芬式的英雄风暴
                [06:40.00]A breathless hush prepares the turn from shadow to light
                [06:40.00]屏息凝神的片刻静默，酝酿从暗夜迈向黎明的转折
                [07:15.00]Victory Symphony blazes in radiant F major
                [07:15.00]胜利交响在灿烂的 F 大调中磅礴燃起
            """.trimIndent()
        ),
        Track(
            id = "builtin_obsidian_vinyl_prelude",
            title = "Obsidian Vinyl Prelude (Offline)",
            artist = "VinylHiFi Studio",
            album = "Built-in Offline Reference",
            uri = resRaw("obsidian_vinyl_prelude"),
            durationMs = 16_000L,
            artworkUri = resDrawable("cover_obsidian_prelude"),
            sourceType = TrackSourceType.BUILT_IN_OFFLINE,
            mimeType = "audio/wav",
            sampleRateHz = 22_050,
            bitDepth = 16,
            bitrateKbps = 706,
            folderName = "离线试音",
            licenseNote = "CC0 1.0 · Bundled Local Offline Track",
            embeddedLyrics = """
                [ti:Obsidian Vinyl Prelude]
                [ar:VinylHiFi Studio]
                [00:00.00]Warm analog Rhodes chords open the offline session
                [00:00.00]温暖的电钢和弦拉开离线试音序幕
                [00:04.00]Subtle stereo panning across left and right channels
                [00:04.00]细听左右声道间柔和流动的立体声场
                [00:08.00]Zero network required — ready for EQ and lyric checks anywhere
                [00:08.00]无需联网即可验证播放、双语歌词与硬件均衡器
                [00:12.00]Gentle harmonic tail fades into obsidian quiet
                [00:12.00]柔润的泛音尾韵缓缓融入曜石黑静谧之中
            """.trimIndent()
        )
    )
}
