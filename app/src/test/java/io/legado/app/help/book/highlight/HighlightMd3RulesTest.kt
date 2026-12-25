package io.legado.app.help.book.highlight

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** legado_md3 的高亮规则 JSON（pattern / targetScope 那套）能不能原样导进 ARC。 */
class HighlightMd3RulesTest {

    private val md3Json = """
    [
      {
        "name": "段落首字",
        "pattern": "(?<=\\A)[\\s　]*[A-Za-z0-9]",
        "targetScope": 2,
        "enabled": false,
        "textColor": -13434880,
        "underlineMode": 0,
        "bgImage": "/data/user/0/io.legato.kazusa/files/bg_images/bg_1.png",
        "bgImageFit": 3,
        "bgImageScale": 3.0,
        "npLeft": 0.0,
        "npRight": 0.32,
        "npTop": 0.1,
        "npBottom": 0.1,
        "fontPath": "/data/user/0/io.legato.kazusa/files/bg_images/font.ttf"
      },
      {
        "name": "高亮对话-墨墟",
        "pattern": "\"[^\"\\n]+\"",
        "targetScope": 0,
        "enabled": true,
        "textColor": -10736128,
        "underlineMode": 3,
        "underlineWidth": 2.0,
        "underlineOffset": 4.0
      }
    ]
    """.trimIndent()

    @Test
    fun detectsMd3ArrayAsHighlightRule() {
        val bytes = md3Json.toByteArray(Charsets.UTF_8)
        assertEquals("highlightRule", HighlightPackageParser.resourceType(bytes))
    }

    @Test
    fun parsesMd3FieldsIntoArcRule() {
        val pack = HighlightPackageParser.parse(md3Json.toByteArray(Charsets.UTF_8))
        assertEquals(2, pack.rules.size)
        val first = pack.rules.first()
        assertEquals("段落首字", first.name)
        assertTrue(first.keyword.contains("\\A"))
        assertTrue(first.isRegex)
        assertEquals(2, first.targetScope)
        assertEquals(2, first.resolvedTargetScope())
        assertFalse(first.titleOnly)
        assertFalse(first.enabled)
        assertEquals(-13434880, first.textColor)
        assertEquals(3, first.bgImageFit)
        assertEquals(3.0f, first.bgImageScale, 0.001f)
        assertEquals(0.32f, first.npRight, 0.001f)
        // 设备本地路径没有对应资源：不写进 asset，只留一条兼容提示。
        assertNull(first.asset)
        assertTrue(pack.warnings.any { it.contains("背景图") })
        assertTrue(pack.warnings.any { it.contains("字体文件") })
    }

    @Test
    fun keepsUnderlineAndScopeFromMd3() {
        val pack = HighlightPackageParser.parse(md3Json.toByteArray(Charsets.UTF_8))
        val second = pack.rules.last()
        assertEquals(3, second.underlineMode)
        assertEquals(2.0f, second.underlineWidth, 0.001f)
        assertEquals(4.0f, second.underlineOffset, 0.001f)
        assertEquals(0, second.resolvedTargetScope())
    }

    @Test
    fun strikethroughFallsBackToCss() {
        val json = """[{"pattern":"【注】","underlineMode":6}]"""
        val rule = HighlightPackageParser.parse(json.toByteArray(Charsets.UTF_8)).rules.single()
        assertEquals(0, rule.underlineMode)
        assertTrue(rule.styleCssText.contains("line-through"))
    }

    @Test
    fun arcPackageStillParsesThroughLegacyPath() {
        val json = """[{"keyword":"正文","styleType":"textColor"}]"""
        val rule = HighlightPackageParser.parse(json.toByteArray(Charsets.UTF_8)).rules.single()
        assertEquals("正文", rule.keyword)
        assertFalse(rule.isRegex)
    }
}
