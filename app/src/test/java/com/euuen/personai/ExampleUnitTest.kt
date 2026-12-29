package com.euuen.personai

import com.euuen.personai.ui.markdown.CodePalette
import com.euuen.personai.ui.markdown.MathPreprocessor
import com.euuen.personai.ui.markdown.highlightCode
import org.commonmark.ext.gfm.strikethrough.Strikethrough
import org.commonmark.ext.gfm.strikethrough.StrikethroughExtension
import org.commonmark.ext.gfm.tables.TableBlock
import org.commonmark.ext.gfm.tables.TablesExtension
import org.commonmark.ext.task.list.items.TaskListItemMarker
import org.commonmark.ext.task.list.items.TaskListItemsExtension
import org.commonmark.node.BulletList
import org.commonmark.node.FencedCodeBlock
import org.commonmark.node.Heading
import org.commonmark.parser.Parser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    private val parser = Parser.builder()
        .extensions(
            listOf(
                TablesExtension.create(),
                StrikethroughExtension.create(),
                TaskListItemsExtension.create(),
            ),
        )
        .build()

    @Test
    fun markdownExtensions_parseHeadingsTablesTasksAndStreamingCode() {
        val sample = """
            # 标题一
            
            支持 **粗体** 与 ~~删除线~~。
            
            - [x] 已完成任务
            - [ ] 待办任务
            
            | 特性 | 状态 |
            | :--- | :---: |
            | 流式输出 | 已支持 |
            
            ```kotlin
            suspend fun greet(name: String): String {
                return "Hello, ${'$'}name"
        """.trimIndent()

        val doc = parser.parse(sample)
        assertTrue(doc.firstChild is Heading)

        var node = doc.firstChild
        var hasTable = false
        var hasTaskChecked = false
        var hasFencedCode = false
        var hasStrike = false

        while (node != null) {
            when (node) {
                is TableBlock -> hasTable = true
                is FencedCodeBlock -> {
                    hasFencedCode = true
                    assertEquals("kotlin", node.info)
                }
                is BulletList -> {
                    val firstItem = node.firstChild
                    val marker = firstItem?.firstChild as? TaskListItemMarker
                    if (marker?.isChecked == true) hasTaskChecked = true
                }
                else -> {
                    var inline = node.firstChild
                    while (inline != null) {
                        if (inline is Strikethrough) hasStrike = true
                        inline = inline.next
                    }
                }
            }
            node = node.next
        }

        assertTrue(hasTable)
        assertTrue(hasTaskChecked)
        assertTrue(hasFencedCode)
        assertTrue(hasStrike)
    }

    @Test
    fun mathPreprocessor_extractsLatexAndSkipsCode() {
        val input = """
            Inline ${'$'}x^2${'$'} and \(a+b\).
            
            \[
            \sin^2 t + \cos^2 t = 1
            \]
            
            ${'$'}${'$'}\frac{1}{2}${'$'}${'$'}
            
            ```kotlin
            val price = "${'$'}x"
            ```
            
            Price is ${'$'}5 and ${'$'}10.
        """.trimIndent()

        val result = MathPreprocessor.preprocess(input)
        val formulas = result.formulas
        assertEquals(4, formulas.size)
        assertEquals("x^2", formulas[0].latex)
        assertEquals(false, formulas[0].display)
        assertEquals("a+b", formulas[1].latex)
        assertTrue(formulas[2].display)
        assertTrue(formulas[2].latex.contains("\\sin^2 t"))
        assertTrue(formulas[3].display)
        assertTrue(formulas[3].latex.contains("\\frac{1}{2}"))
        assertTrue(result.text.contains("val price = \"\$x\""))
        assertTrue(result.text.contains("Price is \$5 and \$10."))
    }

    @Test
    fun codeSyntaxHighlighter_preservesCodeAndAppliesSpans() {
        val code = """
            @Composable
            fun Greeting(count: Int = 42) {
                // Render text
                val label = "Items"
            }
        """.trimIndent()
        val highlighted = highlightCode(code, "kotlin", CodePalette.Dark)
        assertEquals(code, highlighted.text)
        assertNotNull(highlighted.spanStyles)
        assertTrue(highlighted.spanStyles.size >= 4)
    }
}
