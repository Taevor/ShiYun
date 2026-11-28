package com.shi.yun.data.dictionary

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 百度汉语在线字典服务单元测试
 *
 * 验证五组规定测试词汇（单字、词语、成语）的真实网络获取与 Jsoup 解析结果：
 * 1. 山（单字）
 * 2. 月（单字）
 * 3. 明月（普通词语）
 * 4. 春风（普通词语）
 * 5. 海阔天空（成语）
 */
class OnlineDictionaryServiceTest {

    private val service = OnlineDictionaryService()

    @Test
    fun testQuerySingleCharacterShan() = runBlocking {
        val result = service.query("山")
        assertTrue("查询「山」应该成功: ${result.exceptionOrNull()?.message}", result.isSuccess)
        val entry = result.getOrNull()
        assertNotNull(entry)
        assertEquals("山", entry!!.keyword)
        assertNotNull(entry.pinyin)
        assertTrue("拼音应包含 shān: ${entry.pinyin}", entry.pinyin!!.contains("shān"))
        assertTrue("释义不应为空", entry.definitions.isNotEmpty())
        val combined = entry.definitions.joinToString(" ")
        assertTrue("释义应包含山或高耸: $combined", combined.contains("高") || combined.contains("土石") || combined.contains("山"))
    }

    @Test
    fun testQuerySingleCharacterYue() = runBlocking {
        val result = service.query("月")
        assertTrue("查询「月」应该成功: ${result.exceptionOrNull()?.message}", result.isSuccess)
        val entry = result.getOrNull()
        assertNotNull(entry)
        assertEquals("月", entry!!.keyword)
        assertNotNull(entry.pinyin)
        assertTrue("拼音应包含 yuè: ${entry.pinyin}", entry.pinyin!!.contains("yuè"))
        assertTrue("释义不应为空", entry.definitions.isNotEmpty())
        val combined = entry.definitions.joinToString(" ")
        assertTrue("释义应包含月球或月亮: $combined", combined.contains("月球") || combined.contains("月亮"))
    }

    @Test
    fun testQueryWordMingYue() = runBlocking {
        val result = service.query("明月")
        assertTrue("查询「明月」应该成功: ${result.exceptionOrNull()?.message}", result.isSuccess)
        val entry = result.getOrNull()
        assertNotNull(entry)
        assertEquals("明月", entry!!.keyword)
        assertNotNull(entry.pinyin)
        assertTrue("拼音应包含 míng: ${entry.pinyin}", entry.pinyin!!.contains("míng"))
        assertTrue("释义不应为空", entry.definitions.isNotEmpty())
        val combined = entry.definitions.joinToString(" ")
        assertTrue("释义应包含明朗的月亮: $combined", combined.contains("月亮"))
    }

    @Test
    fun testQueryWordChunFeng() = runBlocking {
        val result = service.query("春风")
        assertTrue("查询「春风」应该成功: ${result.exceptionOrNull()?.message}", result.isSuccess)
        val entry = result.getOrNull()
        assertNotNull(entry)
        assertEquals("春风", entry!!.keyword)
        assertNotNull(entry.pinyin)
        assertTrue("拼音应包含 chūn: ${entry.pinyin}", entry.pinyin!!.contains("chūn"))
        assertTrue("释义不应为空", entry.definitions.isNotEmpty())
        val combined = entry.definitions.joinToString(" ")
        assertTrue("释义应包含春天或风: $combined", combined.contains("春天") || combined.contains("风"))
    }

    @Test
    fun testQueryIdiomHaiKuoTianKong() = runBlocking {
        val result = service.query("海阔天空")
        assertTrue("查询「海阔天空」应该成功: ${result.exceptionOrNull()?.message}", result.isSuccess)
        val entry = result.getOrNull()
        assertNotNull(entry)
        assertEquals("海阔天空", entry!!.keyword)
        assertNotNull(entry.pinyin)
        assertTrue("拼音应包含 hǎi: ${entry.pinyin}", entry.pinyin!!.contains("hǎi"))
        assertTrue("释义不应为空", entry.definitions.isNotEmpty())
        val combined = entry.definitions.joinToString(" ")
        assertTrue("释义应包含辽阔或开阔: $combined", combined.contains("辽阔") || combined.contains("开阔") || combined.contains("边际"))
    }

    @Test
    fun testQueryPunctuationCleaning() = runBlocking {
        // 测试带有标点符号和空格的输入
        val result = service.query(" “海阔天空”！ ")
        assertTrue(result.isSuccess)
        assertEquals("海阔天空", result.getOrNull()?.keyword)
    }

    @Test
    fun testMemoryCacheHit() = runBlocking {
        val first = service.query("山")
        assertTrue(first.isSuccess)
        val second = service.query("山")
        assertTrue(second.isSuccess)
        // 引用相等或数据一致
        assertEquals(first.getOrNull(), second.getOrNull())
    }
}
