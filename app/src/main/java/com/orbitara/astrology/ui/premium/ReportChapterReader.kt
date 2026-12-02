package com.orbitara.astrology.ui.premium

import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.utils.report.Block
import com.orbitara.astrology.utils.report.ReportDocument
import kotlinx.coroutines.launch

@Composable
internal fun ReportChapterReader(
    document: ReportDocument?,
    unlocked: Boolean,
    onClose: () -> Unit,
    status: @Composable () -> Unit = {},
    actions: @Composable () -> Unit = {},
) {
    val sections = document?.sections.orEmpty().let { if (unlocked) it else it.take(2) }
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var contentsOpen by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxSize(), color = OrbitaraTheme.colors.canvas) {
            Column(Modifier.safeDrawingPadding()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box {
                        TextButton(onClick = { contentsOpen = true }, enabled = sections.isNotEmpty()) {
                            Text("Contents")
                        }
                        DropdownMenu(expanded = contentsOpen, onDismissRequest = { contentsOpen = false }) {
                            sections.forEachIndexed { index, section ->
                                DropdownMenuItem(
                                    text = { Text(section.title) },
                                    onClick = {
                                        contentsOpen = false
                                        scope.launch { list.scrollToItem(index + 1) }
                                    },
                                )
                            }
                        }
                    }
                    androidx.compose.material3.IconButton(onClick = onClose) {
                        androidx.compose.material3.Icon(com.orbitara.astrology.ui.components.OrbitaraIcons.Close, contentDescription = "Close", modifier = Modifier.size(20.dp))
                    }
                }
                LazyColumn(
                    state = list,
                    modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(24.dp),
                ) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (document != null) {
                                SelectionContainer {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        ReportHeading(document.cover.title, major = true)
                                        ReportText(document.cover.subtitle)
                                        if (document.cover.subjectLine.isNotBlank()) ReportText(document.cover.subjectLine)
                                        if (document.cover.dateLine.isNotBlank()) ReportText(document.cover.dateLine)
                                    }
                                }
                            }
                            status()
                        }
                    }
                    itemsIndexed(sections, key = { _, section -> section.id }) { _, section ->
                        SelectionContainer {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                HorizontalDivider()
                                ReportHeading(section.title, major = true)
                                section.subtitle?.let { ReportText(it) }
                                section.blocks.forEach { ReportTextBlock(it) }
                            }
                        }
                    }
                    item {
                        Column(Modifier.padding(bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (document != null) {
                                HorizontalDivider()
                                SelectionContainer {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (!unlocked) ReportText("Unlock the full report to read the remaining chapters.")
                                        ReportText(document.frameNote)
                                        if (unlocked) document.provenance.forEach { ReportText(it) }
                                    }
                                }
                            }
                            actions()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportHeading(text: String, major: Boolean = false) {
    Text(
        text,
        style = if (major) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium,
        modifier = Modifier.semantics { heading() },
    )
}

@Composable
private fun ReportText(text: String, italic: Boolean = false) {
    Text(
        text,
        style = MaterialTheme.typography.bodyLarge,
        fontStyle = if (italic) FontStyle.Italic else FontStyle.Normal,
    )
}

@Composable
private fun ReportTextBlock(block: Block) {
    when (block) {
        is Block.Heading -> {
            ReportHeading(block.title)
            block.subtitle?.let { ReportText(it) }
        }
        is Block.SubHeading -> ReportHeading(block.text)
        is Block.Paragraph -> ReportText(block.text, italic = block.italic)
        is Block.PullQuote -> {
            ReportText(block.text, italic = true)
            block.attribution?.let { ReportText(it) }
        }
        is Block.DefinitionList -> ReportRows(block.items)
        is Block.DataTable -> {
            block.header?.let { (label, value) -> ReportHeading("$label · $value") }
            ReportRows(block.rows)
        }
        is Block.Checklist -> ReportChecklist(block.title, block.items)
        is Block.Callout -> {
            ReportHeading(block.title)
            ReportText(block.body)
        }
        is Block.TwoUp -> {
            ReportChecklist(block.leftTitle, block.leftItems)
            ReportChecklist(block.rightTitle, block.rightItems)
        }
        is Block.Divider -> HorizontalDivider()
        is Block.Plate, is Block.Space, is Block.SoftPageBreak, is Block.PageBreak, is Block.Custom -> Unit
    }
}

@Composable
private fun ReportRows(rows: List<Pair<String, String>>) {
    rows.forEach { (label, value) ->
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = MaterialTheme.typography.labelLarge)
            ReportText(value)
        }
    }
}

@Composable
private fun ReportChecklist(title: String?, items: List<String>) {
    title?.let { ReportHeading(it) }
    items.forEach { ReportText("• $it") }
}
