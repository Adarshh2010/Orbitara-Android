package com.orbitara.astrology.data.reports

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ReportRefreshTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val kind = ReportWriting.Kind.NATAL

    @Test fun `an online open replaces the local report after support regenerates it`() = runBlocking {
        val facts = JSONObject().put("fixture", "online-refresh")
        val key = ReportWriting.keyFor(kind, facts)
        ReportWriting.save(context, kind, key, JSONObject().put("letter", "Original"), "r1")
        val result = ReportWriting.fetchWithStore(context, kind, facts, online = true,
            cachedRequest = { known ->
                assertEquals("r1", known)
                ReportWriting.Result.Written(JSONObject().put("letter", "Repaired"), true, "r2")
            }, writeRequest = { error("Opening a saved report must never generate or charge") })
        assertEquals("Repaired", (result as ReportWriting.Result.Written).prose.getString("letter"))
        assertEquals("Repaired", ReportWriting.load(context, kind, key)?.getString("letter"))
        val again = ReportWriting.fetchWithStore(context, kind, facts, online = true,
            cachedRequest = { known -> assertEquals("r2", known); null },
            writeRequest = { error("No new generation") }) as ReportWriting.Result.Written
        assertEquals("r2", again.revision)
    }

    @Test fun `offline and unavailable refresh keep old format reports readable without generating`() = runBlocking {
        val facts = JSONObject().put("fixture", "offline-refresh")
        val key = ReportWriting.keyFor(kind, facts)
        ReportWriting.save(context, kind, key, JSONObject().put("letter", "Saved before revisions"))
        val offline = ReportWriting.fetchWithStore(context, kind, facts, online = false,
            cachedRequest = { error("Offline opens cannot wait for network") },
            writeRequest = { error("No new generation") }) as ReportWriting.Result.Written
        assertEquals("Saved before revisions", offline.prose.getString("letter"))
        val unavailable = ReportWriting.fetchWithStore(context, kind, facts, online = true,
            cachedRequest = { known -> assertNull(known); null },
            writeRequest = { error("An outage cannot trigger generation") }) as ReportWriting.Result.Written
        assertEquals(offline.prose.toString(), unavailable.prose.toString())
    }
}
