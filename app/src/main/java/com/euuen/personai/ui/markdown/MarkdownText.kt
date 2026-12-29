package com.euuen.personai.ui.markdown

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.foundation.text.selection.DisableSelection
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.euuen.personai.ui.icons.PersonAiIcons
import kotlinx.coroutines.delay
import org.commonmark.ext.gfm.strikethrough.Strikethrough
import org.commonmark.ext.gfm.strikethrough.StrikethroughExtension
import org.commonmark.ext.gfm.tables.TableBlock
import org.commonmark.ext.gfm.tables.TableBody
import org.commonmark.ext.gfm.tables.TableCell
import org.commonmark.ext.gfm.tables.TableHead
import org.commonmark.ext.gfm.tables.TableRow
import org.commonmark.ext.gfm.tables.TablesExtension
import org.commonmark.ext.task.list.items.TaskListItemMarker
import org.commonmark.ext.task.list.items.TaskListItemsExtension
import org.commonmark.node.BlockQuote
import org.commonmark.node.BulletList
import org.commonmark.node.Code
import org.commonmark.node.Emphasis
import org.commonmark.node.FencedCodeBlock
import org.commonmark.node.HardLineBreak
import org.commonmark.node.Heading
import org.commonmark.node.HtmlBlock
import org.commonmark.node.HtmlInline
import org.commonmark.node.Image
import org.commonmark.node.IndentedCodeBlock
import org.commonmark.node.Link
import org.commonmark.node.ListItem
import org.commonmark.node.Node
import org.commonmark.node.OrderedList
import org.commonmark.node.Paragraph
import org.commonmark.node.SoftLineBreak
import org.commonmark.node.StrongEmphasis
import org.commonmark.node.Text
import org.commonmark.node.ThematicBreak

fun copyTextToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
}

private data class InlineStyleColors(
    val codeBackground: Color,
    val codeText: Color,
    val linkColor: Color,
    val cursorColor: Color,
)

private class MathRenderContext(
    val formulas: List<MathFormula>,
    val textColor: Color,
    val textColorArgb: Int,
    val inlineTextSizePx: Float,
    val blockTextSizePx: Float,
    val density: Density,
) {
    fun bitmap(index: Int): ImageBitmap? {
        val formula = formulas.getOrNull(index) ?: return null
        return MarkdownCache.mathBitmap(
            latex = formula.latex,
            display = formula.display,
            colorArgb = textColorArgb,
            textSizePx = if (formula.display) blockTextSizePx else inlineTextSizePx,
        )
    }

    fun inlineEntry(index: Int): Pair<String, InlineTextContent>? {
        val bitmap = bitmap(index) ?: return null
        val width = with(density) { bitmap.width.toSp() }
        val height = with(density) { bitmap.height.toSp() }
        val id = "math_inline_$index"
        val content = InlineTextContent(
            Placeholder(
                width = width,
                height = height,
                placeholderVerticalAlign = PlaceholderVerticalAlign.TextCenter,
            ),
        ) {
            MathBitmapView(bitmap = bitmap)
        }
        return id to content
    }
}

private data class InlineBuildResult(
    val text: AnnotatedString,
    val inlineContent: Map<String, InlineTextContent>,
)

@Composable
private fun MathBitmapView(
    bitmap: ImageBitmap,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val width = with(density) { bitmap.width.toDp() }
    val height = with(density) { bitmap.height.toDp() }
    Image(
        bitmap = bitmap,
        contentDescription = null,
        contentScale = ContentScale.FillBounds,
        modifier = modifier.size(width, height),
    )
}

@Composable
private fun MathBlockView(
    index: Int,
    mathContext: MathRenderContext,
    modifier: Modifier = Modifier,
) {
    val bitmap = mathContext.bitmap(index)
    if (bitmap == null) {
        val fallback = mathContext.formulas.getOrNull(index)?.latex.orEmpty()
        Text(
            text = fallback,
            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
            color = mathContext.textColor,
            modifier = modifier,
        )
        return
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.Center,
    ) {
        MathBitmapView(bitmap = bitmap)
    }
}

@Composable
fun MarkdownContent(
    markdown: String,
    modifier: Modifier = Modifier,
    textColor: Color = MaterialTheme.colorScheme.onSurface,
    isStreaming: Boolean = false,
    enableSelection: Boolean = true,
) {
    val synchronizedDocument = remember(markdown, isStreaming) {
        if (isStreaming) MarkdownCache.parse(markdown) else MarkdownCache.document(markdown)
    }
    val document = synchronizedDocument.document

    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val density = LocalDensity.current
    val inlineColors = InlineStyleColors(
        codeBackground = if (isDark) {
            MaterialTheme.colorScheme.surfaceContainerHighest
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        codeText = if (isDark) Color(0xFFF2C97D) else Color(0xFF8C2D56),
        linkColor = MaterialTheme.colorScheme.primary,
        cursorColor = MaterialTheme.colorScheme.primary,
    )
    val mathContext = remember(synchronizedDocument, textColor, isDark, density) {
        MathRenderContext(
            formulas = synchronizedDocument.formulas,
            textColor = textColor,
            textColorArgb = textColor.toArgb(),
            inlineTextSizePx = with(density) { 16.sp.toPx() },
            blockTextSizePx = with(density) { 18.sp.toPx() },
            density = density,
        )
    }

    val body: @Composable () -> Unit = {
        BlockList(
            parent = document,
            textColor = textColor,
            inlineColors = inlineColors,
            mathContext = mathContext,
            isDark = isDark,
            isStreamingTail = isStreaming,
            listDepth = 0,
            modifier = modifier,
        )
    }

    if (enableSelection) {
        SelectionContainer { body() }
    } else {
        body()
    }
}

@Composable
private fun BlockList(
    parent: Node,
    textColor: Color,
    inlineColors: InlineStyleColors,
    mathContext: MathRenderContext,
    isDark: Boolean,
    isStreamingTail: Boolean,
    listDepth: Int,
    modifier: Modifier = Modifier,
    startNode: Node? = parent.firstChild,
) {
    val children = remember(parent, startNode) {
        val list = mutableListOf<Node>()
        var curr = startNode
        while (curr != null) {
            list += curr
            curr = curr.next
        }
        list
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        children.forEachIndexed { index, node ->
            val isTail = isStreamingTail && index == children.lastIndex
            MarkdownBlock(
                node = node,
                textColor = textColor,
                inlineColors = inlineColors,
                mathContext = mathContext,
                isDark = isDark,
                isStreamingTail = isTail,
                listDepth = listDepth,
            )
        }
    }
}

@Composable
private fun MarkdownBlock(
    node: Node,
    textColor: Color,
    inlineColors: InlineStyleColors,
    mathContext: MathRenderContext,
    isDark: Boolean,
    isStreamingTail: Boolean,
    listDepth: Int,
) {
    val uriHandler = LocalUriHandler.current
    val baseStyle = MaterialTheme.typography.bodyLarge.copy(color = textColor)

    when (node) {
        is Heading -> {
            val headingStyle = headingTextStyle(node.level, textColor)
            val inline = remember(node, inlineColors, isStreamingTail, mathContext) {
                buildInlineAnnotatedString(
                    parent = node,
                    inlineColors = inlineColors,
                    uriHandler = uriHandler,
                    appendCursor = isStreamingTail,
                    mathContext = mathContext,
                )
            }
            Column(modifier = Modifier.padding(top = if (node.previous != null) 4.dp else 0.dp)) {
                Text(
                    text = inline.text,
                    style = headingStyle,
                    inlineContent = inline.inlineContent,
                )
                if (node.level <= 2) {
                    Spacer(Modifier.height(4.dp))
                    HorizontalDivider(
                        thickness = 0.8.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                    )
                }
            }
        }

        is Paragraph -> {
            val displayMathIndex = remember(node, mathContext) {
                val onlyChild = node.firstChild
                if (onlyChild is Text && onlyChild.next == null) {
                    val idx = MathPreprocessor.singlePlaceholderIndex(onlyChild.literal.orEmpty())
                    if (idx != null && mathContext.formulas.getOrNull(idx)?.display == true) idx else null
                } else {
                    null
                }
            }
            if (displayMathIndex != null) {
                MathBlockView(index = displayMathIndex, mathContext = mathContext)
            } else {
                val inline = remember(node, inlineColors, isStreamingTail, mathContext) {
                    buildInlineAnnotatedString(
                        parent = node,
                        inlineColors = inlineColors,
                        uriHandler = uriHandler,
                        appendCursor = isStreamingTail,
                        mathContext = mathContext,
                    )
                }
                Text(
                    text = inline.text,
                    style = baseStyle,
                    inlineContent = inline.inlineContent,
                )
            }
        }

        is FencedCodeBlock -> {
            val language = node.info?.trim()?.split(Regex("\\s+"))?.firstOrNull().orEmpty()
            val code = node.literal?.trimEnd('\n', '\r').orEmpty()
            CodeBlockCard(
                code = code,
                language = language,
                isDark = isDark,
                showStreamingCursor = isStreamingTail,
                cursorColor = inlineColors.cursorColor,
            )
        }

        is IndentedCodeBlock -> {
            val code = node.literal?.trimEnd('\n', '\r').orEmpty()
            CodeBlockCard(
                code = code,
                language = "",
                isDark = isDark,
                showStreamingCursor = isStreamingTail,
                cursorColor = inlineColors.cursorColor,
            )
        }

        is BlockQuote -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
                    .clip(RoundedCornerShape(topEnd = 10.dp, bottomEnd = 10.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.85f)),
            ) {
                Box(
                    modifier = Modifier
                        .width(3.5.dp)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.8f)),
                )
                BlockList(
                    parent = node,
                    textColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    inlineColors = inlineColors,
                    mathContext = mathContext,
                    isDark = isDark,
                    isStreamingTail = isStreamingTail,
                    listDepth = listDepth,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }

        is BulletList -> {
            val items = remember(node) { collectDirectChildren(node) }
            val bulletGlyph = when (listDepth % 3) {
                0 -> "•"
                1 -> "◦"
                else -> "▪"
            }
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                items.forEachIndexed { idx, item ->
                    if (item is ListItem) {
                        MarkdownListItemRow(
                            item = item,
                            defaultMarker = bulletGlyph,
                            isOrdered = false,
                            textColor = textColor,
                            inlineColors = inlineColors,
                            mathContext = mathContext,
                            isDark = isDark,
                            isStreamingTail = isStreamingTail && idx == items.lastIndex,
                            listDepth = listDepth,
                        )
                    }
                }
            }
        }

        is OrderedList -> {
            val items = remember(node) { collectDirectChildren(node) }
            val startNum = node.markerStartNumber ?: 1
            val delimiter = node.markerDelimiter ?: "."
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                items.forEachIndexed { idx, item ->
                    if (item is ListItem) {
                        MarkdownListItemRow(
                            item = item,
                            defaultMarker = "${startNum + idx}$delimiter",
                            isOrdered = true,
                            textColor = textColor,
                            inlineColors = inlineColors,
                            mathContext = mathContext,
                            isDark = isDark,
                            isStreamingTail = isStreamingTail && idx == items.lastIndex,
                            listDepth = listDepth,
                        )
                    }
                }
            }
        }

        is TableBlock -> {
            MarkdownTable(
                tableBlock = node,
                textColor = textColor,
                inlineColors = inlineColors,
                mathContext = mathContext,
                uriHandler = uriHandler,
            )
        }

        is ThematicBreak -> {
            HorizontalDivider(
                modifier = Modifier.padding(vertical = 4.dp),
                thickness = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
            )
        }

        is HtmlBlock -> {
            val raw = node.literal?.trim().orEmpty()
            if (raw.isNotEmpty()) {
                Text(
                    text = raw,
                    style = baseStyle.copy(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 13.5.sp,
                    ),
                )
            }
        }

        else -> {
            if (node.firstChild != null) {
                BlockList(
                    parent = node,
                    textColor = textColor,
                    inlineColors = inlineColors,
                    mathContext = mathContext,
                    isDark = isDark,
                    isStreamingTail = isStreamingTail,
                    listDepth = listDepth,
                )
            }
        }
    }
}

@Composable
private fun MarkdownListItemRow(
    item: ListItem,
    defaultMarker: String,
    isOrdered: Boolean,
    textColor: Color,
    inlineColors: InlineStyleColors,
    mathContext: MathRenderContext,
    isDark: Boolean,
    isStreamingTail: Boolean,
    listDepth: Int,
) {
    val taskMarker = item.firstChild as? TaskListItemMarker
    val firstContentNode = if (taskMarker != null) taskMarker.next else item.firstChild

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
    ) {
        if (taskMarker != null) {
            DisableSelection {
                TaskCheckboxBadge(
                    checked = taskMarker.isChecked,
                    modifier = Modifier.padding(top = 3.dp, end = 8.dp),
                )
            }
        } else {
            DisableSelection {
                Text(
                    text = defaultMarker,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = if (isOrdered) FontWeight.SemiBold else FontWeight.Bold,
                    ),
                    modifier = Modifier
                        .padding(end = 8.dp)
                        .width(if (isOrdered) 24.dp else 14.dp),
                    textAlign = if (isOrdered) TextAlign.End else TextAlign.Center,
                )
            }
        }

        if (firstContentNode != null) {
            BlockList(
                parent = item,
                startNode = firstContentNode,
                textColor = textColor,
                inlineColors = inlineColors,
                mathContext = mathContext,
                isDark = isDark,
                isStreamingTail = isStreamingTail,
                listDepth = listDepth + 1,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun TaskCheckboxBadge(
    checked: Boolean,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(4.dp)
    if (checked) {
        Box(
            modifier = modifier
                .size(17.dp)
                .clip(shape)
                .background(MaterialTheme.colorScheme.primary),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(12.dp),
            )
        }
    } else {
        Box(
            modifier = modifier
                .size(17.dp)
                .border(
                    width = 1.5.dp,
                    color = MaterialTheme.colorScheme.outline,
                    shape = shape,
                ),
        )
    }
}

@Composable
private fun CodeBlockCard(
    code: String,
    language: String,
    isDark: Boolean,
    showStreamingCursor: Boolean,
    cursorColor: Color,
) {
    val context = LocalContext.current
    var copied by remember { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1800)
            copied = false
        }
    }

    val containerBg = if (isDark) Color(0xFF14161F) else Color(0xFFF3F4F9)
    val headerBg = if (isDark) Color(0xFF1D202D) else Color(0xFFE7E9F2)
    val borderColor = if (isDark) Color(0xFF2D3144) else Color(0xFFD5D8E6)
    val palette = if (isDark) CodePalette.Dark else CodePalette.Light

    val highlighted = remember(code, language, isDark, showStreamingCursor) {
        val base = highlightCode(code = code, language = language, palette = palette)
        if (!showStreamingCursor) {
            base
        } else {
            buildAnnotatedString {
                append(base)
                withStyle(SpanStyle(color = cursorColor, fontWeight = FontWeight.Bold)) {
                    append("▍")
                }
            }
        }
    }

    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(containerBg)
            .border(1.dp, borderColor, shape),
    ) {
        DisableSelection {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(headerBg)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = language.ifBlank { "code" }.lowercase(),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                )
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable {
                            copyTextToClipboard(context, "code", code)
                            copied = true
                        }
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = if (copied) Icons.Filled.Check else PersonAiIcons.ContentCopy,
                        contentDescription = "复制代码",
                        modifier = Modifier.size(14.dp),
                        tint = if (copied) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                    Text(
                        text = if (copied) "已复制" else "复制",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (copied) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Text(
                text = highlighted,
                style = TextStyle(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 13.sp,
                    lineHeight = 19.5.sp,
                ),
            )
        }
    }
}

private data class ParsedTableCell(
    val node: TableCell,
    val alignment: TableCell.Alignment?,
    val plainLength: Int,
)

private data class ParsedTableData(
    val headerRows: List<List<ParsedTableCell>>,
    val bodyRows: List<List<ParsedTableCell>>,
    val columnWidths: List<Dp>,
)

@Composable
private fun MarkdownTable(
    tableBlock: TableBlock,
    textColor: Color,
    inlineColors: InlineStyleColors,
    mathContext: MathRenderContext,
    uriHandler: UriHandler,
) {
    val tableData = remember(tableBlock) {
        val headers = mutableListOf<List<ParsedTableCell>>()
        val bodies = mutableListOf<List<ParsedTableCell>>()
        var section = tableBlock.firstChild
        while (section != null) {
            when (section) {
                is TableHead -> headers += collectTableRows(section)
                is TableBody -> bodies += collectTableRows(section)
            }
            section = section.next
        }
        val allRows = headers + bodies
        val colCount = allRows.maxOfOrNull { it.size } ?: 0
        val widths = List(colCount) { col ->
            val maxChars = allRows.maxOfOrNull { row -> row.getOrNull(col)?.plainLength ?: 0 } ?: 4
            (maxChars * 9 + 28).coerceIn(76, 230).dp
        }
        ParsedTableData(headers, bodies, widths)
    }

    if (tableData.columnWidths.isEmpty()) return

    val shape = RoundedCornerShape(10.dp)
    val borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
    val headerBg = MaterialTheme.colorScheme.surfaceContainerHigh

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
    ) {
        Surface(
            shape = shape,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.border(1.dp, borderColor, shape),
        ) {
            Column(modifier = Modifier.width(IntrinsicSize.Max)) {
                tableData.headerRows.forEachIndexed { rowIdx, row ->
                    MarkdownTableRowView(
                        row = row,
                        columnWidths = tableData.columnWidths,
                        isHeader = true,
                        backgroundColor = headerBg,
                        textColor = textColor,
                        borderColor = borderColor,
                        inlineColors = inlineColors,
                        mathContext = mathContext,
                        uriHandler = uriHandler,
                    )
                    if (rowIdx < tableData.headerRows.lastIndex || tableData.bodyRows.isNotEmpty()) {
                        HorizontalDivider(thickness = 1.dp, color = borderColor)
                    }
                }
                tableData.bodyRows.forEachIndexed { rowIdx, row ->
                    MarkdownTableRowView(
                        row = row,
                        columnWidths = tableData.columnWidths,
                        isHeader = false,
                        backgroundColor = if (rowIdx % 2 == 1) {
                            MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.5f)
                        } else {
                            Color.Transparent
                        },
                        textColor = textColor,
                        borderColor = borderColor,
                        inlineColors = inlineColors,
                        mathContext = mathContext,
                        uriHandler = uriHandler,
                    )
                    if (rowIdx < tableData.bodyRows.lastIndex) {
                        HorizontalDivider(thickness = 0.7.dp, color = borderColor.copy(alpha = 0.6f))
                    }
                }
            }
        }
    }
}

@Composable
private fun MarkdownTableRowView(
    row: List<ParsedTableCell>,
    columnWidths: List<Dp>,
    isHeader: Boolean,
    backgroundColor: Color,
    textColor: Color,
    borderColor: Color,
    inlineColors: InlineStyleColors,
    mathContext: MathRenderContext,
    uriHandler: UriHandler,
) {
    Row(
        modifier = Modifier
            .background(backgroundColor)
            .height(IntrinsicSize.Min),
    ) {
        columnWidths.forEachIndexed { colIndex, colWidth ->
            val cell = row.getOrNull(colIndex)
            val align = when (cell?.alignment) {
                TableCell.Alignment.CENTER -> TextAlign.Center
                TableCell.Alignment.RIGHT -> TextAlign.End
                else -> TextAlign.Start
            }
            val inline = remember(cell?.node, inlineColors, mathContext) {
                if (cell == null) {
                    InlineBuildResult(AnnotatedString(""), emptyMap())
                } else {
                    buildInlineAnnotatedString(
                        parent = cell.node,
                        inlineColors = inlineColors,
                        uriHandler = uriHandler,
                        appendCursor = false,
                        mathContext = mathContext,
                    )
                }
            }
            Box(
                modifier = Modifier
                    .width(colWidth)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            ) {
                Text(
                    text = inline.text,
                    textAlign = align,
                    inlineContent = inline.inlineContent,
                    modifier = Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = textColor,
                        fontWeight = if (isHeader) FontWeight.SemiBold else FontWeight.Normal,
                    ),
                )
            }
            if (colIndex < columnWidths.lastIndex) {
                Box(
                    modifier = Modifier
                        .width(0.7.dp)
                        .fillMaxHeight()
                        .background(borderColor.copy(alpha = 0.6f)),
                )
            }
        }
    }
}

private fun collectTableRows(section: Node): List<List<ParsedTableCell>> {
    val rows = mutableListOf<List<ParsedTableCell>>()
    var rowNode = section.firstChild
    while (rowNode != null) {
        if (rowNode is TableRow) {
            val cells = mutableListOf<ParsedTableCell>()
            var cellNode = rowNode.firstChild
            while (cellNode != null) {
                if (cellNode is TableCell) {
                    cells += ParsedTableCell(
                        node = cellNode,
                        alignment = cellNode.alignment,
                        plainLength = estimateDisplayLength(cellNode),
                    )
                }
                cellNode = cellNode.next
            }
            rows += cells
        }
        rowNode = rowNode.next
    }
    return rows
}

private fun estimateDisplayLength(node: Node): Int {
    var total = 0
    var child = node.firstChild
    while (child != null) {
        total += when (child) {
            is Text -> displayWeight(child.literal.orEmpty())
            is Code -> displayWeight(child.literal.orEmpty()) + 2
            else -> estimateDisplayLength(child)
        }
        child = child.next
    }
    return total
}

private fun displayWeight(s: String): Int {
    var w = 0
    for (ch in s) {
        w += if (ch.code > 0x7F) 2 else 1
    }
    return w
}

private fun collectDirectChildren(parent: Node): List<Node> {
    val result = mutableListOf<Node>()
    var curr = parent.firstChild
    while (curr != null) {
        result += curr
        curr = curr.next
    }
    return result
}

@Composable
private fun headingTextStyle(level: Int, color: Color): TextStyle = when (level) {
    1 -> MaterialTheme.typography.headlineSmall.copy(
        color = color,
        fontWeight = FontWeight.Bold,
        fontSize = 21.sp,
        lineHeight = 28.sp,
    )
    2 -> MaterialTheme.typography.titleLarge.copy(
        color = color,
        fontWeight = FontWeight.Bold,
        fontSize = 18.5.sp,
        lineHeight = 25.sp,
    )
    3 -> MaterialTheme.typography.titleMedium.copy(
        color = color,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.5.sp,
        lineHeight = 23.sp,
    )
    4 -> MaterialTheme.typography.titleSmall.copy(
        color = color,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.5.sp,
        lineHeight = 22.sp,
    )
    else -> MaterialTheme.typography.bodyLarge.copy(
        color = color,
        fontWeight = FontWeight.SemiBold,
    )
}

private fun buildInlineAnnotatedString(
    parent: Node,
    inlineColors: InlineStyleColors,
    uriHandler: UriHandler,
    appendCursor: Boolean,
    mathContext: MathRenderContext,
): InlineBuildResult {
    val inlineContent = mutableMapOf<String, InlineTextContent>()
    val annotated = buildAnnotatedString {
        appendInlineChildren(parent, inlineColors, uriHandler, mathContext, inlineContent)
        if (appendCursor) {
            withStyle(SpanStyle(color = inlineColors.cursorColor, fontWeight = FontWeight.Bold)) {
                append("▍")
            }
        }
    }
    return InlineBuildResult(annotated, inlineContent)
}

private fun AnnotatedString.Builder.appendTextWithMath(
    literal: String,
    mathContext: MathRenderContext,
    inlineContent: MutableMap<String, InlineTextContent>,
) {
    if (!literal.contains(MathPreprocessor.PLACEHOLDER_REGEX)) {
        append(literal)
        return
    }
    var last = 0
    for (match in MathPreprocessor.PLACEHOLDER_REGEX.findAll(literal)) {
        if (match.range.first > last) {
            append(literal, last, match.range.first)
        }
        val index = match.groupValues[1].toIntOrNull()
        val entry = index?.let { mathContext.inlineEntry(it) }
        if (index != null && entry != null) {
            inlineContent[entry.first] = entry.second
            appendInlineContent(
                entry.first,
                alternateText = mathContext.formulas.getOrNull(index)?.latex ?: match.value,
            )
        } else {
            val fallback = index?.let { mathContext.formulas.getOrNull(it)?.latex } ?: match.value
            withStyle(
                SpanStyle(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 13.sp,
                ),
            ) {
                append(fallback)
            }
        }
        last = match.range.last + 1
    }
    if (last < literal.length) {
        append(literal, last, literal.length)
    }
}

private fun AnnotatedString.Builder.appendInlineChildren(
    parent: Node,
    inlineColors: InlineStyleColors,
    uriHandler: UriHandler,
    mathContext: MathRenderContext,
    inlineContent: MutableMap<String, InlineTextContent>,
) {
    var child = parent.firstChild
    while (child != null) {
        when (child) {
            is Text -> appendTextWithMath(child.literal.orEmpty(), mathContext, inlineContent)

            is Code -> {
                withStyle(
                    SpanStyle(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 13.5.sp,
                        background = inlineColors.codeBackground,
                        color = inlineColors.codeText,
                    ),
                ) {
                    append("\u00A0")
                    append(child.literal.orEmpty())
                    append("\u00A0")
                }
            }

            is Emphasis -> {
                withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                    appendInlineChildren(child, inlineColors, uriHandler, mathContext, inlineContent)
                }
            }

            is StrongEmphasis -> {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                    appendInlineChildren(child, inlineColors, uriHandler, mathContext, inlineContent)
                }
            }

            is Strikethrough -> {
                withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough)) {
                    appendInlineChildren(child, inlineColors, uriHandler, mathContext, inlineContent)
                }
            }

            is Link -> {
                val rawUrl = child.destination.orEmpty().trim()
                val normalizedUrl = if (
                    rawUrl.isNotEmpty() &&
                    !rawUrl.contains("://") &&
                    !rawUrl.startsWith("mailto:")
                ) {
                    "https://$rawUrl"
                } else {
                    rawUrl
                }
                val link = LinkAnnotation.Url(
                    url = normalizedUrl,
                    styles = TextLinkStyles(
                        style = SpanStyle(
                            color = inlineColors.linkColor,
                            textDecoration = TextDecoration.Underline,
                            fontWeight = FontWeight.Medium,
                        ),
                    ),
                    linkInteractionListener = {
                        if (normalizedUrl.isNotEmpty()) {
                            runCatching { uriHandler.openUri(normalizedUrl) }
                        }
                    },
                )
                withLink(link) {
                    if (child.firstChild != null) {
                        appendInlineChildren(child, inlineColors, uriHandler, mathContext, inlineContent)
                    } else {
                        append(rawUrl)
                    }
                }
            }

            is Image -> {
                val alt = buildString {
                    var c = child.firstChild
                    while (c != null) {
                        if (c is Text) append(c.literal.orEmpty())
                        c = c.next
                    }
                }.ifBlank { "图片" }
                val dest = child.destination.orEmpty()
                if (dest.isNotEmpty()) {
                    val link = LinkAnnotation.Url(
                        url = dest,
                        styles = TextLinkStyles(
                            style = SpanStyle(
                                color = inlineColors.linkColor,
                                textDecoration = TextDecoration.Underline,
                            ),
                        ),
                        linkInteractionListener = {
                            runCatching { uriHandler.openUri(dest) }
                        },
                    )
                    withLink(link) {
                        append("[$alt]")
                    }
                } else {
                    append("[$alt]")
                }
            }

            is SoftLineBreak -> append("\n")
            is HardLineBreak -> append("\n")

            is HtmlInline -> {
                val tag = child.literal.orEmpty()
                if (tag.equals("<br>", ignoreCase = true) ||
                    tag.equals("<br/>", ignoreCase = true) ||
                    tag.equals("<br />", ignoreCase = true)
                ) {
                    append("\n")
                } else {
                    append(tag)
                }
            }

            else -> {
                if (child.firstChild != null) {
                    appendInlineChildren(child, inlineColors, uriHandler, mathContext, inlineContent)
                }
            }
        }
        child = child.next
    }
}
