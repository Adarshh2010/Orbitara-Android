package com.orbitara.astrology.ui.premium

import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.orbitara.astrology.data.AccountScopedData
import com.orbitara.astrology.data.reports.ReportArchive
import com.orbitara.astrology.data.reports.ReportWriting
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.utils.DownloadSaver
import com.orbitara.astrology.utils.PosterStock
import com.orbitara.astrology.utils.report.ReportDocument
import com.orbitara.astrology.utils.report.ReportPdfRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun SavedReportsDialog(onClose: () -> Unit) {
    val context = LocalContext.current
    val openingEpoch = remember { AccountScopedData.epoch.intValue }
    val epoch = AccountScopedData.epoch.intValue
    val session = remember { ReportWriting.session() }
    if (openingEpoch != epoch || session == null || !session.isCurrent()) {
        LaunchedEffect(epoch) { onClose() }
        return
    }

    val entries by produceState<List<ReportArchive.Entry>?>(null, session) {
        value = withContext(Dispatchers.IO) { ReportArchive.list(context, session) }
    }
    var selected by remember { mutableStateOf<ReportArchive.Entry?>(null) }
    val entry = selected
    if (entry != null) {
        ArchivedReportReader(entry, session, onClose = { selected = null })
        return
    }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = OrbitaraTheme.colors.canvas) {
            Column(Modifier.safeDrawingPadding()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Saved reports", style = com.orbitara.astrology.theme.OrbitaraTitle.copy(fontSize = 30.sp, lineHeight = 36.sp),
                        modifier = Modifier.semantics { heading() })
                    androidx.compose.material3.IconButton(onClick = onClose) {
                        androidx.compose.material3.Icon(com.orbitara.astrology.ui.components.OrbitaraIcons.Close, contentDescription = "Close", modifier = Modifier.size(20.dp))
                    }
                }
                val saved = entries
                when {
                    saved == null -> com.orbitara.astrology.ui.components.ActivityIndicator(Modifier.padding(24.dp).size(20.dp))
                    saved.isEmpty() -> Text(
                        "Completed reports are saved here for your account. Open a report from Profile to get started.",
                        modifier = Modifier.padding(24.dp),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    else -> LazyColumn {
                        items(saved, key = { it.id }) { report ->
                            val cover = report.document.cover
                            val subtitle = listOf(cover.subjectLine, cover.dateLine)
                                .filter { it.isNotBlank() && it != cover.title }
                                .joinToString(" · ")
                            val c = com.orbitara.astrology.ui.home.today.rememberTodayColors()
                            Column(
                                Modifier.fillMaxWidth().clickable { if (session.isCurrent()) selected = report }
                                    .padding(horizontal = 24.dp, vertical = 16.dp),
                            ) {
                                Text(report.document.kind.title(), style = com.orbitara.astrology.theme.OrbitaraTitle.copy(fontSize = 21.sp, lineHeight = 27.sp), color = c.ink)
                                if (subtitle.isNotBlank()) Text(subtitle, style = com.orbitara.astrology.ui.home.today.TodayCaption, color = c.inkSecondary)
                            }
                            com.orbitara.astrology.ui.home.today.TodayHairline(Modifier.padding(horizontal = 24.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ArchivedReportReader(entry: ReportArchive.Entry, session: ReportWriting.Session, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val stock = if (OrbitaraTheme.colors.isDark) PosterStock.Midnight else PosterStock.Ivory
    var exporting by remember(entry.id) { mutableStateOf(false) }
    var message by remember(entry.id) { mutableStateOf<String?>(null) }
    ReportChapterReader(
        document = entry.document,
        unlocked = true,
        onClose = onClose,
        actions = {
            com.orbitara.astrology.ui.home.today.TodayPrimaryPill(
                text = if (exporting) "Preparing PDF…" else "Share PDF",
                onClick = {
                    exporting = true
                    message = null
                    scope.launch {
                        try {
                            val file = withContext(Dispatchers.IO) {
                                if (!session.isCurrent()) return@withContext null
                                val result = ReportPdfRenderer.render(
                                    context, entry.document, stock,
                                    minSections = ReportArchive.minimumSections(entry.document.kind),
                                    availableData = entry.availableData,
                                )
                                (result as? ReportPdfRenderer.Result.Success)?.output?.file?.let {
                                    if (session.isCurrent()) it else {
                                        it.delete()
                                        null
                                    }
                                }
                            }
                            if (!session.isCurrent()) {
                                file?.delete()
                            } else if (file == null) {
                                message = "Couldn’t prepare the PDF. Please try again."
                            } else if (!DownloadSaver.share(context, file, title = entry.document.kind.title())) {
                                message = "Couldn’t open the share sheet. Please try again."
                            }
                        } finally {
                            exporting = false
                        }
                    }
                },
                enabled = !exporting,
                modifier = Modifier.fillMaxWidth(),
            )
            message?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        },
    )
}

private fun ReportDocument.Kind.title(): String = when (this) {
    ReportDocument.Kind.COMPATIBILITY -> "Compatibility report"
    ReportDocument.Kind.YEAR_AHEAD -> "Your 2027"
    ReportDocument.Kind.NATAL -> "Birth chart report"
}
