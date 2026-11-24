package com.orbitara.astrology.data.reports

import android.content.Context
import android.util.Base64
import com.orbitara.astrology.data.BackendApiClient
import com.orbitara.astrology.utils.report.ReportDocument
import com.orbitara.astrology.utils.report.ReportPdfRenderer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * A report the reader bought also goes to their own email as the PDF (iOS: ReportMailer.swift;
 * backend POST /report-email → lifecycleService.reportEmail). Called by [ReportArchive.save] the
 * first time a report is saved, so each purchase is mailed once. Best effort: the report is
 * already open and saved on the phone.
 */
object ReportMailer {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** The latest line to show under a report ("We've also emailed the PDF to …"), or null. */
    private val _notice = MutableStateFlow<String?>(null)
    val notice: StateFlow<String?> = _notice

    fun sendInBackground(context: Context, document: ReportDocument, availableData: Set<String>) {
        val app = context.applicationContext
        _notice.value = "📩 Sending the PDF to your email…"
        scope.launch {
            val result = runCatching {
                ReportPdfRenderer.render(app, document, stockFor(), minSections = ReportArchive.minimumSections(document.kind), availableData = availableData)
            }.getOrNull()
            val file = (result as? ReportPdfRenderer.Result.Success)?.output?.file
            if (file == null) { _notice.value = null; return@launch }
            val email = runCatching {
                val base64 = Base64.encodeToString(file.readBytes(), Base64.NO_WRAP)
                BackendApiClient.sendReportEmail(document.cover.title, "Orbitara – ${document.cover.title}", base64)
            }.getOrNull()
            runCatching { file.parentFile?.deleteRecursively() }
            _notice.value = when {
                email == null -> null
                email.isNotBlank() -> "📩 We’ve also emailed the PDF to $email."
                else -> "📩 We’ve also emailed the PDF to you."
            }
            if (email != null) {
                kotlinx.coroutines.withContext(Dispatchers.Main) {
                    com.orbitara.astrology.ui.components.OrbitaraToastController.showSuccess(
                        "📩 Your report is in your inbox",
                        if (email.isNotBlank()) "We sent the PDF to $email." else "We sent the PDF to your email.",
                    )
                }
            }
        }
    }

    private fun stockFor() = com.orbitara.astrology.utils.PosterStock.Ivory
}
