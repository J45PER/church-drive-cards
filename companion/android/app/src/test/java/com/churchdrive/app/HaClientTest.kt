package com.churchdrive.app

import com.churchdrive.app.ha.HaClient
import com.churchdrive.app.ha.IconPack
import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Test

class HaClientTest {
    @Test
    fun websocketUrlFromHttp() {
        assertEquals("ws://ha.local:8123/api/websocket", HaClient.websocketUrl("http://ha.local:8123/"))
        assertEquals("wss://ha.example.com/api/websocket", HaClient.websocketUrl("https://ha.example.com"))
        assertEquals("ws://192.168.1.5:8123/api/websocket", HaClient.websocketUrl("192.168.1.5:8123"))
    }

    @Test
    fun parsesStates() {
        val arr = JSONArray("""[{"entity_id":"light.a","state":"on","attributes":{"friendly_name":"A"}}]""")
        val states = HaClient.parseStates(arr)
        assertEquals("on", states["light.a"]?.state)
        assertEquals("A", states["light.a"]?.friendlyName)
    }

    @Test
    fun readsThePacksLoaderAndItsChunks() {
        // The pack since 2026.12.0: a loader with a manifest (icon name to chunk number) and a chunk list, and the drawings in the chunks.
        val loader = """var CHUNKS = ["cbi-0.js?v=6785de68","cbi-1.js?v=51b51e0d"];
var MANIFEST = {"02tv":0,"go":1,"ring-stick-up-cam":1};
var icons = await loadChunk(MANIFEST[name]);"""
        assertEquals(mapOf("02tv" to 0, "go" to 1, "ring-stick-up-cam" to 1), IconPack.parseManifest(loader))
        assertEquals(listOf("cbi-0.js?v=6785de68", "cbi-1.js?v=51b51e0d"), IconPack.parseChunks(loader))
        // The loader is accepted as the pack when it is downloaded (it has no `var icons`), the old file too, an error page is not.
        assertEquals(true, IconPack.isPack("var CHUNKS = [\"a.js\"];\nvar MANIFEST = {\"go\":0};"))
        assertEquals(true, IconPack.isPack("var icons = {};"))
        assertEquals(false, IconPack.isPack("<html>404</html>"))
        // The old single file has neither.
        assertEquals(emptyMap<String, Int>(), IconPack.parseManifest("var icons = {\"a\":[0,0,24,24,\"M0 0z\"]};"))
        // A chunk is read the same way as the old file.
        val chunk = """export default {
  "go":[0,0,24,24,"M17.724 16.177Z"],
  "ring-stick-up-cam":[0,0,24,24,"m8.808 2Z"]
};"""
        assertEquals(24f to "M17.724 16.177Z", IconPack.parse(chunk, "go"))
        assertEquals(24f to "m8.808 2Z", IconPack.parse(chunk, "ring-stick-up-cam"))
    }

    @Test
    fun findsIconInPack() {
        val pack = """var icons = {
  "02tv":[0,0,24,24,"m16.5 8.2Z"],
  "centris-two":[0,0,24,24,"m21.915 13.989-1.64-1.641Z"],
  "wide":[0,0,32,32,"M0 0h32v32z"]
};"""
        assertEquals(24f to "m21.915 13.989-1.64-1.641Z", IconPack.parse(pack, "centris-two"))
        assertEquals(32f to "M0 0h32v32z", IconPack.parse(pack, "wide"))
        assertEquals(null, IconPack.parse(pack, "missing"))
    }
}
