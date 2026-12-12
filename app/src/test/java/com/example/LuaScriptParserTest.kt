package com.example

import com.example.data.model.ScriptOrigin
import com.example.data.parser.LuaScriptParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LuaScriptParserTest {

    @Test
    fun extractsLoadstringWithHttpGetAndGetgenv() {
        val comment = """
            Here is the working script!
            getgenv().AutoFarm = true
            loadstring(game:HttpGet("https://raw.githubusercontent.com/demo/hub/main/loader.lua"))()
        """.trimIndent()

        val result = LuaScriptParser.extractFromText(comment, ScriptOrigin.PINNED_COMMENT)
        assertEquals(1, result.scripts.size)
        assertTrue(result.scripts.first().code.contains("getgenv().AutoFarm = true"))
        assertTrue(result.scripts.first().code.contains("loadstring(game:HttpGet("))
        assertEquals(1, result.links.size)
        assertEquals(
            "https://raw.githubusercontent.com/demo/hub/main/loader.lua",
            result.links.first().fetchableRawUrl
        )
    }

    @Test
    fun unwrapsYoutubeRedirectAndConvertsPastebinToRaw() {
        val desc = "Script link: https://www.youtube.com/redirect?event=video_description&q=https%3A%2F%2Fpastebin.com%2FAbCd1234"
        val result = LuaScriptParser.extractFromText(desc, ScriptOrigin.DESCRIPTION)
        assertEquals(1, result.links.size)
        assertEquals("https://pastebin.com/AbCd1234", result.links.first().url)
        assertEquals("https://pastebin.com/raw/AbCd1234", result.links.first().fetchableRawUrl)
    }
}
