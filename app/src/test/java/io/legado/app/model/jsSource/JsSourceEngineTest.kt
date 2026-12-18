package io.legado.app.model.jsSource

import io.legado.app.data.entities.Book
import io.legado.app.data.entities.BookSource
import io.legado.app.exception.NoStackTraceException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * JS 单文件书源引擎的纯 JVM 验证：config 提取、函数校验、返回值归一化、JSON→实体映射。
 * 不依赖 Android 运行时，可在 :app:testAppDebugUnitTest 下直接跑。
 */
class JsSourceEngineTest {

    private val script = """
        var config = {
          bookSourceUrl: "https://example.test",
          bookSourceName: "示例JS源",
          bookSourceType: 0,
          exploreUrl: [ { title: "玄幻", url: "https://example.test/sort/1" } ]
        }
        function explore(url, page) { return [] }
        function search(key, page) { return [] }
        function getChapters(book) { return [] }
        function getContent(chapter, book) { return "" }
    """.trimIndent()

    private fun source() = BookSource(bookSourceUrl = "https://s.test", bookSourceName = "源")

    @Test
    fun extractsConfigFromVarScript() {
        val s = JsSourceConfig.extract(script)
        assertEquals("https://example.test", s.bookSourceUrl)
        assertEquals("示例JS源", s.bookSourceName)
        assertTrue(s.isJsSource())
        assertEquals(script, s.mainJs)
        // exploreUrl 数组形态归一化为 JSON 数组字符串，exploreKinds() 可直接消费
        val exploreUrl = s.exploreUrl
        assertNotNull(exploreUrl)
        assertTrue(exploreUrl!!.startsWith("["))
        assertTrue(exploreUrl.contains("玄幻"))
    }

    /** 模板用 const 声明 config，必须同样能取到 */
    @Test
    fun extractsConfigFromConstScript() {
        val constScript = script.replaceFirst("var config", "const config")
        val s = JsSourceConfig.extract(constScript)
        assertEquals("https://example.test", s.bookSourceUrl)
    }

    @Test
    fun missingRequiredFunctionIsRejected() {
        val broken = """
            var config = { bookSourceUrl: "https://a.test", bookSourceName: "a" }
            function search(key, page) { return [] }
        """.trimIndent()
        var thrown: NoStackTraceException? = null
        try {
            JsSourceConfig.extract(broken)
        } catch (e: NoStackTraceException) {
            thrown = e
        }
        assertNotNull("缺少 getChapters/getContent 应当被拒绝", thrown)
        assertTrue(thrown!!.message!!.contains("getChapters"))
    }

    /** exploreUrl 声明了但没有 explore 函数 → 拒绝 */
    @Test
    fun exploreUrlWithoutExploreFunctionIsRejected() {
        val broken = script.replace("function explore(url, page) { return [] }", "")
        var thrown: NoStackTraceException? = null
        try {
            JsSourceConfig.extract(broken)
        } catch (e: NoStackTraceException) {
            thrown = e
        }
        assertNotNull("exploreUrl 与 explore 必须成对", thrown)
        assertTrue(thrown!!.message!!.contains("explore"))
    }

    @Test
    fun stampsLastUpdateTime() {
        val text = """var config = { bookSourceUrl: "https://a.test", lastUpdateTime: 111 }"""
        val stamped = JsSourceConfig.stampLastUpdateTime(text, 222)
        assertNotNull(stamped)
        assertTrue(stamped!!.contains("lastUpdateTime: 222"))
        assertNull(JsSourceConfig.stampLastUpdateTime("var config = {}", 222))
    }

    @Test
    fun normalizeJsResultShapes() {
        assertNull(JsSourceEngine.normalizeJsResult(null))
        assertEquals("abc", JsSourceEngine.normalizeJsResult("abc"))
        // GSON 在本仓库配置为美化输出，断言只比较去空白后的语义
        val arr = JsSourceEngine.normalizeJsResult(arrayListOf(1, 2))
        assertNotNull(arr)
        assertEquals("[1,2]", arr!!.replace(Regex("\\s"), ""))
    }

    @Test
    fun parseSearchBooksInjectsOriginAndDropsInvalid() {
        val json = """
            [
              {"name":"书一","bookUrl":"https://s.test/b/1","author":"作者"},
              {"name":"缺地址"}
            ]
        """.trimIndent()
        val list = JsSourceMarshaller.parseSearchBooks(json, source())
        assertEquals(1, list.size)
        assertEquals("https://s.test", list[0].origin)
        assertEquals("源", list[0].originName)
        assertEquals("书一", list[0].name)
    }

    @Test
    fun parseChaptersAbsolutizesAndIndexes() {
        val book = Book(bookUrl = "https://s.test/b/1", tocUrl = "https://s.test/b/1/")
        val json = """
            [
              {"title":"第一章","url":"/c/1"},
              {"title":"第二章","url":"https://s.test/c/2"}
            ]
        """.trimIndent()
        val chapters = JsSourceMarshaller.parseChapters(json, book, source())
        assertEquals(2, chapters.size)
        assertEquals("https://s.test/c/1", chapters[0].url)
        assertEquals(0, chapters[0].index)
        assertEquals(1, chapters[1].index)
        assertEquals(book.bookUrl, chapters[0].bookUrl)
        assertEquals(book.tocUrl, chapters[0].baseUrl)
    }

    @Test
    fun mergeBookInfoKeepsWhitelistOnly() {
        val book = Book(bookUrl = "https://s.test/b/1")
        val json = """{"name":"新书名","kind":"玄幻","bookUrl":"https://evil.test/x","origin":"https://evil.test"}"""
        JsSourceMarshaller.mergeBookInfo(book, json, source())
        assertEquals("新书名", book.name)
        assertEquals("玄幻", book.kind)
        // 主键/来源不受 JS 影响
        assertEquals("https://s.test/b/1", book.bookUrl)
    }
}
