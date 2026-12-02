package com.orbitara.astrology.ui.premium

import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.data.AccountScopedData
import com.orbitara.astrology.data.NatalChartData
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.data.UserProfile
import com.orbitara.astrology.data.birthDateOrNull
import com.orbitara.astrology.data.reports.ReportWriting
import com.orbitara.astrology.utils.NatalReportExport
import com.orbitara.astrology.utils.report.ReportDocument
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun NatalReportReader(
    profile: UserProfile,
    chart: NatalChartData?,
    chartPending: Boolean,
    onRetryChart: () -> Unit,
    onClose: () -> Unit,
    onOpenStudio: () -> Unit,
) {
    val context = LocalContext.current
    val openingEpoch = remember { AccountScopedData.epoch.intValue }
    val epoch = AccountScopedData.epoch.intValue
    val openingProfile = remember { profile }
    val session = remember { ReportWriting.session() }
    if (openingEpoch != epoch || openingProfile != profile || session?.isCurrent?.invoke() == false) {
        LaunchedEffect(epoch, profile) { onClose() }
        return
    }
    val unlocked = session != null && SubscriptionManager.hasNatalChartAccess
    val preparation = remember(chart) { mutableStateOf<Result<NatalReportExport.PreparedReading?>?>(null) }
    LaunchedEffect(chart) {
        val natal = chart ?: return@LaunchedEffect
        preparation.value = withContext(Dispatchers.Default) {
            runCatching { NatalReportExport.prepareReading(profile, natal) }
        }
    }
    val prepared = preparation.value?.getOrNull()
    var personal by remember(prepared, unlocked) { mutableStateOf<ReportDocument?>(null) }
    var writing by remember(prepared, unlocked) { mutableStateOf(unlocked) }
    var attempt by remember { mutableIntStateOf(0) }
    var showCheckout by remember { mutableStateOf(false) }

    LaunchedEffect(prepared, unlocked, attempt) {
        val source = prepared ?: return@LaunchedEffect
        if (!unlocked) return@LaunchedEffect
        writing = true
        val result = withContext(Dispatchers.IO) {
            NatalReportExport.personalReading(context, profile, source, session)
        }
        if (session.isCurrent()) {
            personal = result
            writing = false
        }
    }

    if (showCheckout) {
        Dialog(
            onDismissRequest = { showCheckout = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Surface(Modifier.fillMaxSize(), color = OrbitaraTheme.colors.canvas) {
                NatalChartUnlockScreen(
                    onDismiss = { showCheckout = false },
                    onPurchased = { showCheckout = false },
                )
            }
        }
        return
    }

    ReportChapterReader(
        document = personal ?: prepared?.library,
        unlocked = unlocked,
        onClose = onClose,
        status = {
            val status = when {
                chartPending -> "Calculating your birth chart…"
                chart == null && profile.birthDateOrNull() == null -> "Add your full date of birth in Profile to prepare this report."
                chart == null -> "Your chart couldn’t be prepared."
                preparation.value == null -> "Preparing your chart reading…"
                prepared == null || (prepared.library == null && personal == null && (!unlocked || !writing)) ->
                    "Your chart reading couldn’t be prepared."
                unlocked && writing -> "Preparing your personal reading…"
                unlocked && personal == null -> "You can read the placement guide while your personal reading is unavailable."
                else -> null
            }
            if (status != null) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(status, style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                    if ((chart == null && !chartPending && profile.birthDateOrNull() != null) ||
                        (preparation.value != null && prepared == null)) {
                        TextButton(onClick = onRetryChart) { Text("Try again") }
                    } else if (unlocked && !writing && personal == null && prepared != null) {
                        TextButton(onClick = { attempt++ }) { Text("Try personal reading again") }
                    }
                }
            }
        },
        actions = {
            if (personal != null || prepared?.library != null) {
                when {
                    unlocked -> com.orbitara.astrology.ui.home.today.TodayPrimaryPill("Open print studio", onClick = { if (session.isCurrent()) onOpenStudio() }, modifier = Modifier.fillMaxWidth())
                    session == null -> Text("Log in from Profile to open and keep the full report.")
                    else -> com.orbitara.astrology.ui.home.today.TodayPrimaryPill("See your full chart", onClick = { if (session.isCurrent()) showCheckout = true }, modifier = Modifier.fillMaxWidth())
                }
            }
        },
    )
}
