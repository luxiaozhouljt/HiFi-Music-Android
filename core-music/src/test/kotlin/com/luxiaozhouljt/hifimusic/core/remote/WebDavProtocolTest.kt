package com.luxiaozhouljt.hifimusic.core.remote

import com.luxiaozhouljt.hifimusic.core.model.RemoteServerConfig
import com.luxiaozhouljt.hifimusic.core.model.RemoteServerType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WebDavProtocolTest {

    private val server = RemoteServerConfig(
        id = "dav1",
        name = "Home Alist WebDAV",
        type = RemoteServerType.WEBDAV,
        baseUrl = "http://100.64.0.8:5244/dav",
        username = "admin",
        password = "pw",
        rootPath = "/Music"
    )

    @Test
    fun `parses WebDAV PROPFIND XML, skips self directory, pairs cover art and sidecar lrc`() {
        val xml = """
            <?xml version="1.0" encoding="utf-8"?>
            <D:multistatus xmlns:D="DAV:">
              <D:response>
                <D:href>/dav/Music/</D:href>
                <D:propstat><D:prop><D:resourcetype><D:collection/></D:resourcetype></D:prop></D:propstat>
              </D:response>
              <D:response>
                <D:href>/dav/Music/Jazz/</D:href>
                <D:propstat><D:prop><D:displayname>Jazz</D:displayname><D:resourcetype><D:collection/></D:resourcetype></D:prop></D:propstat>
              </D:response>
              <D:response>
                <D:href>/dav/Music/cover.jpg</D:href>
                <D:propstat><D:prop><D:getcontenttype>image/jpeg</D:getcontenttype><D:getcontentlength>42100</D:getcontentlength></D:prop></D:propstat>
              </D:response>
              <D:response>
                <D:href>/dav/Music/01%20-%20%E5%91%A8%E6%9D%B0%E4%BC%A6%20-%20%E5%A4%9C%E6%9B%B2.flac</D:href>
                <D:propstat><D:prop><D:getcontenttype>audio/flac</D:getcontenttype><D:getcontentlength>28400123</D:getcontentlength></D:prop></D:propstat>
              </D:response>
              <D:response>
                <D:href>/dav/Music/01%20-%20%E5%91%A8%E6%9D%B0%E4%BC%A6%20-%20%E5%A4%9C%E6%9B%B2.lrc</D:href>
                <D:propstat><D:prop><D:getcontenttype>text/plain</D:getcontenttype><D:getcontentlength>1024</D:getcontentlength></D:prop></D:propstat>
              </D:response>
            </D:multistatus>
        """.trimIndent()

        val listing = WebDavProtocol.parsePropfindXml(
            xmlContent = xml,
            requestedDirUrl = "http://100.64.0.8:5244/dav/Music/",
            server = server
        )

        assertEquals(1, listing.subdirectories.size)
        assertEquals("Jazz", listing.subdirectories[0].name)

        assertEquals(1, listing.tracks.size)
        val track = listing.tracks[0]
        assertEquals("夜曲", track.title)
        assertEquals("周杰伦", track.artist)
        assertEquals("FLAC", track.qualityInfo.badgeText)
        assertEquals("http://100.64.0.8:5244/dav/Music/cover.jpg", track.artworkUri)
        assertNotNull(track.sidecarLyricUri)
        assertTrue(track.sidecarLyricUri!!.endsWith(".lrc"))
    }

    @Test
    fun `builds valid Basic Auth header`() {
        val header = WebDavProtocol.buildBasicAuthHeader("admin", "pw")
        assertEquals("Basic YWRtaW46cHc=", header)
    }

    @Test
    fun `encodes spaces and Chinese segments in WebDAV directory URLs and parses PROPFIND cleanly`() {
        val cjkServer = server.copy(rootPath = "/我的音乐/My Jazz")
        val encodedUrl = WebDavProtocol.buildDirectoryUrl(cjkServer)
        assertEquals("http://100.64.0.8:5244/dav/%E6%88%91%E7%9A%84%E9%9F%B3%E4%B9%90/My%20Jazz/", encodedUrl)

        val xml = """
            <?xml version="1.0" encoding="utf-8"?>
            <D:multistatus xmlns:D="DAV:">
              <D:response>
                <D:href>/dav/%E6%88%91%E7%9A%84%E9%9F%B3%E4%B9%90/My%20Jazz/</D:href>
                <D:propstat><D:prop><D:resourcetype><D:collection/></D:resourcetype></D:prop></D:propstat>
              </D:response>
              <D:response>
                <D:href>/dav/%E6%88%91%E7%9A%84%E9%9F%B3%E4%B9%90/My%20Jazz/Miles%20Davis%20-%20Blue%20in%20Green.flac</D:href>
                <D:propstat><D:prop><D:getcontenttype>audio/flac</D:getcontenttype></D:prop></D:propstat>
              </D:response>
            </D:multistatus>
        """.trimIndent()

        val listing = WebDavProtocol.parsePropfindXml(xml, encodedUrl, cjkServer)
        assertEquals(1, listing.tracks.size)
        assertEquals("Blue in Green", listing.tracks[0].title)
        assertEquals("Miles Davis", listing.tracks[0].artist)
        assertEquals("My Jazz", listing.tracks[0].album)
    }
}
