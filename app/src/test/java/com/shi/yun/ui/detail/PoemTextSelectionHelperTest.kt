package com.shi.yun.ui.detail

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 诗词正文选词与分词算法单元测试
 */
class PoemTextSelectionHelperTest {

    @Test
    fun testSelectTwoCharWordInFiveCharPoem() {
        val line = "床前明月光，疑是地上霜。"
        // 点击 '月' (索引 3)
        val selection = PoemTextSelectionHelper.findInitialSelection(line, 0, 3)
        assertNotNull(selection)
        assertEquals("明月", selection!!.selectedText)
        assertEquals("明月", selection.cleanKeyword)
        assertEquals(2, selection.startIndex)
        assertEquals(4, selection.endIndex)
    }

    @Test
    fun testSelectLastSingleCharInFiveCharPoem() {
        val line = "床前明月光，疑是地上霜。"
        // 点击 '光' (索引 4)
        val selection = PoemTextSelectionHelper.findInitialSelection(line, 0, 4)
        assertNotNull(selection)
        assertEquals("光", selection!!.selectedText)
        assertEquals("光", selection.cleanKeyword)
    }

    @Test
    fun testSelectFourCharIdiom() {
        val line = "海阔天空，心驰神往。"
        // 点击 '天' (索引 2)
        val selection = PoemTextSelectionHelper.findInitialSelection(line, 0, 2)
        assertNotNull(selection)
        assertEquals("海阔天空", selection!!.selectedText)
        assertEquals("海阔天空", selection.cleanKeyword)
    }

    @Test
    fun testTapPunctuationSnapsToAdjacentChar() {
        val line = "白日依山尽，黄河入海流。"
        // 点击逗号 (索引 5)
        val selection = PoemTextSelectionHelper.findInitialSelection(line, 0, 5)
        assertNotNull(selection)
        assertEquals("尽", selection!!.selectedText)
    }

    @Test
    fun testSelectWholeClause() {
        val line = "床前明月光，疑是地上霜。"
        val initial = PoemTextSelectionHelper.findInitialSelection(line, 0, 3)!!
        val whole = PoemTextSelectionHelper.selectWholeClause(initial)
        assertEquals("床前明月光", whole.selectedText)
        assertEquals("床前明月光", whole.cleanKeyword)
    }

    @Test
    fun testShrinkToSingleChar() {
        val line = "春风又绿江南岸"
        val initial = PoemTextSelectionHelper.findInitialSelection(line, 0, 0)!!
        assertEquals("春风", initial.selectedText)
        val single = PoemTextSelectionHelper.shrinkToSingleChar(initial)
        assertEquals("春", single.selectedText)
        assertEquals("春", single.cleanKeyword)
    }

    @Test
    fun testCleanPunctuation() {
        val dirty = " “春风又绿江南岸，”！ "
        val clean = PoemTextSelectionHelper.cleanPunctuation(dirty)
        assertEquals("春风又绿江南岸", clean)
    }

    @Test
    fun testExpandAndShrinkManualAdjustment() {
        val line = "床前明月光，疑是地上霜。"
        // 点击 '月' (索引 3) -> 识别为 '明月' (索引 2..4)
        val initial = PoemTextSelectionHelper.findInitialSelection(line, 0, 3)!!
        assertEquals("明月", initial.selectedText)

        // 向左扩一字 -> '前明月'
        val expL = PoemTextSelectionHelper.expandLeft(initial)
        assertEquals("前明月", expL.selectedText)
        assertEquals(1, expL.startIndex)
        assertEquals(4, expL.endIndex)

        // 向左缩一字 -> 回到 '明月'
        val shrL = PoemTextSelectionHelper.shrinkLeft(expL)
        assertEquals("明月", shrL.selectedText)
        assertEquals(2, shrL.startIndex)

        // 向左缩一字 -> 变为 '月'
        val singleMonth = PoemTextSelectionHelper.shrinkLeft(shrL)
        assertEquals("月", singleMonth.selectedText)
        assertEquals(3, singleMonth.startIndex)

        // 向右扩一字 -> 变为 '月光'
        val monthLight = PoemTextSelectionHelper.expandRight(singleMonth)
        assertEquals("月光", monthLight.selectedText)
        assertEquals(3, monthLight.startIndex)
        assertEquals(5, monthLight.endIndex)

        // 测试 adjustRange 任意微调
        val custom = PoemTextSelectionHelper.adjustRange(line, 0, 0, 2)
        assertEquals("床前", custom.selectedText)
    }

    @Test
    fun testTapVersusLongPressHandleFlag() {
        val line = "床前明月光"
        // 普通点按：isLongPressWithHandles 为 false
        val tapSel = PoemTextSelectionHelper.findInitialSelection(line, 0, 0, isLongPressWithHandles = false)
        assertNotNull(tapSel)
        assertFalse(tapSel!!.isLongPressWithHandles)

        // 长按：isLongPressWithHandles 为 true
        val longPressSel = PoemTextSelectionHelper.findInitialSelection(line, 0, 0, isLongPressWithHandles = true)
        assertNotNull(longPressSel)
        assertTrue(longPressSel!!.isLongPressWithHandles)
    }

    @Test
    fun testExtractTextBetweenAndIsCharSelected() {
        val lines = listOf("白日依山尽", "黄河入海流")
        val startPos = PoemTextPosition(0, 2) // '依'
        val endPos = PoemTextPosition(1, 2)   // '入'

        val extracted = PoemTextSelectionHelper.extractTextBetween(startPos, endPos) { lines.getOrNull(it) }
        assertEquals("依山尽黄河", extracted)

        val sel = PoemSelectedText(
            startLineIndex = 0,
            startCharIndex = 2,
            endLineIndex = 1,
            endCharIndex = 2,
            fullLine = lines[0],
            selectedText = extracted,
            cleanKeyword = extracted,
        )

        assertFalse(sel.isCharSelected(0, 1)) // '日'
        assertTrue(sel.isCharSelected(0, 2))  // '依'
        assertTrue(sel.isCharSelected(0, 4))  // '尽'
        assertTrue(sel.isCharSelected(1, 0))  // '黄'
        assertTrue(sel.isCharSelected(1, 1))  // '河'
        assertFalse(sel.isCharSelected(1, 2)) // '入' (end index is exclusive)
    }

    @Test
    fun testSelectWholeClauseAndShrinkAfterMultiLineSelection() {
        val line0 = "白日依山尽，"
        val multiLine = PoemSelectedText(
            startLineIndex = 0,
            startCharIndex = 2,
            endLineIndex = 1,
            endCharIndex = 2,
            fullLine = line0,
            selectedText = "依山尽，黄河",
            cleanKeyword = "依山尽黄河",
            isLongPressWithHandles = true,
        )

        val whole = PoemTextSelectionHelper.selectWholeClause(multiLine)
        assertEquals(0, whole.startLineIndex)
        assertEquals(0, whole.endLineIndex)
        assertEquals("白日依山尽", whole.selectedText)

        val single = PoemTextSelectionHelper.shrinkToSingleChar(multiLine)
        assertEquals(0, single.startLineIndex)
        assertEquals(0, single.endLineIndex)
        assertEquals("依", single.selectedText)
    }
}
