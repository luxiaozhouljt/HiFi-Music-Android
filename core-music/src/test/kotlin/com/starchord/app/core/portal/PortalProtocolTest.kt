package com.starchord.app.core.portal

import com.starchord.app.core.model.RemoteServerConfig
import com.starchord.app.core.model.RemoteServerType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PortalProtocolTest {

    @Test
    fun `parses dynamic client config and normalizes library URL`() {
        val raw = """
            {
              "ok": true,
              "libraryBaseUrl": "https://music.lumastar.top/",
              "libraryName": "星弦云曲库",
              "registrationEnabled": true,
              "inviteCodeRequired": true
            }
        """.trimIndent()

        val parsed = PortalProtocol.parseClientConfig(raw)
        assertNotNull(parsed)
        assertEquals("https://music.lumastar.top", parsed!!.libraryBaseUrl)
        assertEquals("星弦云曲库", parsed.libraryName)
        assertTrue(parsed.registrationEnabled)
        assertTrue(parsed.inviteCodeRequired)
    }

    @Test
    fun `parses latest release and evaluates update eligibility with skip and force rules`() {
        val raw = """
            {
              "ok": true,
              "versionCode": 21,
              "versionName": "4.7.1",
              "notes": "修复若干问题",
              "downloadUrl": "https://r2.lumastar.top/StarChord-4.7.1-release.apk",
              "sha256": "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef",
              "forceUpdate": false,
              "publishedAt": "2026-12-26 03:00:00"
            }
        """.trimIndent()

        val release = PortalProtocol.parseLatestRelease(raw)
        assertNotNull(release)
        assertTrue(PortalProtocol.isUpdateAvailable(release, currentVersionCode = 20))
        assertFalse(PortalProtocol.isUpdateAvailable(release, currentVersionCode = 21))

        // Skipped version suppresses automatic prompt, but manual check still prompts
        assertFalse(
            PortalProtocol.shouldPromptUpdate(
                release = release,
                currentVersionCode = 20,
                skippedVersionCode = 21,
                manualCheck = false
            )
        )
        assertTrue(
            PortalProtocol.shouldPromptUpdate(
                release = release,
                currentVersionCode = 20,
                skippedVersionCode = 21,
                manualCheck = true
            )
        )

        // Force update always prompts even if previously skipped
        assertTrue(
            PortalProtocol.shouldPromptUpdate(
                release = release!!.copy(forceUpdate = true),
                currentVersionCode = 20,
                skippedVersionCode = 21,
                manualCheck = false
            )
        )

        // Dismissed in current session suppresses automatic re-prompt for same version,
        // while a newer release or manual check still prompts
        assertFalse(
            PortalProtocol.shouldPromptUpdate(
                release = release,
                currentVersionCode = 20,
                skippedVersionCode = 0,
                manualCheck = false,
                dismissedInSessionVersionCode = 21
            )
        )
        assertTrue(
            PortalProtocol.shouldPromptUpdate(
                release = release.copy(versionCode = 22, versionName = "4.7.2"),
                currentVersionCode = 20,
                skippedVersionCode = 0,
                manualCheck = false,
                dismissedInSessionVersionCode = 21
            )
        )
        assertTrue(
            PortalProtocol.shouldPromptUpdate(
                release = release,
                currentVersionCode = 20,
                skippedVersionCode = 0,
                manualCheck = true,
                dismissedInSessionVersionCode = 21
            )
        )
    }

    @Test
    fun `verifies SHA-256 hex matching case-insensitively and rejects corrupted hex`() {
        val expected = "090195c62bee7bdd0b9c25bc4cbeb6a487d977f8a6be66dc4be85313271a8703"
        assertTrue(PortalProtocol.isSha256Match(expected, expected.uppercase()))
        assertFalse(PortalProtocol.isSha256Match(expected, "deadbeef"))
        assertFalse(PortalProtocol.isSha256Match("not-a-valid-sha256", expected))
        assertTrue(PortalProtocol.isSha256Match("", expected))
    }

    @Test
    fun `validates self-registration fields accurately`() {
        assertNull(
            PortalProtocol.validateRegistrationInput(
                username = "alice_01",
                password = "secret123",
                confirmPassword = "secret123",
                inviteCode = "STAR2026",
                inviteCodeRequired = true
            )
        )
        assertNotNull(
            PortalProtocol.validateRegistrationInput(
                username = "admin",
                password = "secret123",
                confirmPassword = "secret123",
                inviteCode = "STAR2026",
                inviteCodeRequired = true
            )
        )
        assertNotNull(
            PortalProtocol.validateRegistrationInput(
                username = "alice",
                password = "123",
                confirmPassword = "123",
                inviteCode = "STAR2026",
                inviteCodeRequired = true
            )
        )
        assertNotNull(
            PortalProtocol.validateRegistrationInput(
                username = "alice",
                password = "secret123",
                confirmPassword = "different",
                inviteCode = "STAR2026",
                inviteCodeRequired = true
            )
        )
        assertNotNull(
            PortalProtocol.validateRegistrationInput(
                username = "alice",
                password = "secret123",
                confirmPassword = "secret123",
                inviteCode = "",
                inviteCodeRequired = true
            )
        )
    }

    @Test
    fun `migrates managed cloud server baseUrl without altering custom servers or credentials`() {
        val managed = RemoteServerConfig(
            id = PortalProtocol.BUILTIN_CLOUD_SERVER_ID,
            name = "星弦云曲库",
            type = RemoteServerType.NAVIDROME_SUBSONIC,
            baseUrl = "http://1.2.3.4:4533",
            username = "alice",
            password = "pw",
            isManagedCloud = true
        )
        val custom = RemoteServerConfig(
            id = "srv_custom",
            name = "NAS",
            type = RemoteServerType.WEBDAV,
            baseUrl = "https://nas.local",
            username = "bob",
            password = "pw2",
            isManagedCloud = false
        )

        val (updated, changed) = PortalProtocol.applyManagedCloudUrl(
            servers = listOf(managed, custom),
            config = CloudPortalConfig(
                libraryBaseUrl = "https://hk.lumastar.top",
                libraryName = "星弦云曲库"
            )
        )
        assertTrue(changed)
        assertEquals("https://hk.lumastar.top", updated[0].baseUrl)
        assertEquals("alice", updated[0].username)
        assertEquals("pw", updated[0].password)
        assertEquals("https://nas.local", updated[1].baseUrl)

        val (_, secondChanged) = PortalProtocol.applyManagedCloudUrl(
            servers = updated,
            config = CloudPortalConfig(libraryBaseUrl = "https://hk.lumastar.top")
        )
        assertFalse(secondChanged)
    }

    @Test
    fun `formats Markdown release notes into clean readable plain text`() {
        val md = """
            ### 核心改进
            - **内置云曲库**：通过 `/api/client-config` 自动同步
              - 修复 `·  ·` 尾点问题
            - *普通项目*保持可读
        """.trimIndent()

        val formatted = PortalProtocol.formatReleaseNotesForDisplay(md)
        assertFalse(formatted.contains("###"))
        assertFalse(formatted.contains("**"))
        assertFalse(formatted.contains("`"))
        assertEquals(
            "核心改进\n• 内置云曲库：通过 /api/client-config 自动同步\n  · 修复 ·  · 尾点问题\n• *普通项目*保持可读",
            formatted
        )
    }
}
