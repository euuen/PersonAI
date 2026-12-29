package com.euuen.personai.ui.markdown

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import org.commonmark.ext.gfm.strikethrough.StrikethroughExtension
import org.commonmark.ext.gfm.tables.TablesExtension
import org.commonmark.ext.task.list.items.TaskListItemsExtension
import org.commonmark.node.Node
import org.commonmark.parser.Parser
import ru.noties.jlatexmath.JLatexMathDrawable

data class MarkdownDocument(
    val document: Node,
    val formulas: List<MathFormula>,
)

internal val MarkdownParser: Parser by lazy {
    Parser.builder()
        .extensions(
            listOf(
                TablesExtension.create(),
                StrikethroughExtension.create(),
                TaskListItemsExtension.create(),
            ),
        )
        .build()
}

private data class MathBitmapKey(
    val latex: String,
    val display: Boolean,
    val colorArgb: Int,
    val textSizePx: Float,
)

// JLaTeXMath 0.2.0 reuses the outline paint from boxes and lines for subsequent glyphs.
private class MathCanvas(bitmap: Bitmap) : Canvas(bitmap) {
    private val glyphPaint = Paint()

    override fun drawText(text: CharArray, index: Int, count: Int, x: Float, y: Float, paint: Paint) {
        glyphPaint.set(paint)
        glyphPaint.style = Paint.Style.FILL
        glyphPaint.isAntiAlias = true
        super.drawText(text, index, count, x, y, glyphPaint)
    }
}

/**
 * App-level LRU caches for parsed Markdown documents and rasterized LaTeX formulas.
 * Keeps scrolling smooth: when a message scrolls out of view and back, its document and
 * formula bitmaps are reused instead of being re-parsed / re-rendered on the main thread.
 */
object MarkdownCache {
    private const val MAX_DOCUMENTS = 64
    private const val MAX_MATH_BITMAPS = 160

    private val documents = object : LinkedHashMap<String, MarkdownDocument>(MAX_DOCUMENTS, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, MarkdownDocument>?): Boolean =
            size > MAX_DOCUMENTS
    }

    private val mathBitmaps = object : LinkedHashMap<MathBitmapKey, ImageBitmap?>(MAX_MATH_BITMAPS, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<MathBitmapKey, ImageBitmap?>?): Boolean =
            size > MAX_MATH_BITMAPS
    }

    fun document(source: String): MarkdownDocument {
        synchronized(this) {
            documents[source]?.let { return it }
        }
        val result = parse(source)
        synchronized(this) {
            documents[source] = result
        }
        return result
    }

    internal fun parse(source: String): MarkdownDocument {
        val preprocessed = MathPreprocessor.preprocess(source)
        return MarkdownDocument(MarkdownParser.parse(preprocessed.text), preprocessed.formulas)
    }

    fun mathBitmap(latex: String, display: Boolean, colorArgb: Int, textSizePx: Float): ImageBitmap? {
        val key = MathBitmapKey(latex, display, colorArgb, textSizePx)
        synchronized(this) {
            if (mathBitmaps.containsKey(key)) {
                return mathBitmaps[key]
            }
        }
        val rendered = renderMathBitmap(latex, colorArgb, textSizePx)
        synchronized(this) {
            mathBitmaps[key] = rendered
        }
        return rendered
    }

    private fun renderMathBitmap(latex: String, colorArgb: Int, textSizePx: Float): ImageBitmap? {
        val drawable = runCatching {
            JLatexMathDrawable.builder(latex)
                .textSize(textSizePx)
                .color(colorArgb)
                .build()
        }.getOrNull() ?: return null
        val width = drawable.intrinsicWidth
        val height = drawable.intrinsicHeight
        if (width <= 0 || height <= 0) return null
        return runCatching {
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = MathCanvas(bitmap)
            drawable.setBounds(0, 0, width, height)
            drawable.draw(canvas)
            bitmap.prepareToDraw()
            bitmap.asImageBitmap()
        }.getOrNull()
    }
}
