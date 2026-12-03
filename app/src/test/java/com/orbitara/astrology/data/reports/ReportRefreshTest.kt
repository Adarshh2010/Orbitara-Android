package com.orbitara.astrology.data.reports

import android.content.Context
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`
import java.io.File

// Robolectric supplies the real org.json; the plain unit-test stubs return null from it.
@org.junit.runner.RunWith(org.robolectric.RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [34], application = android.app.Application::class)
class ReportRefreshTest {
    @get:Rule val work = TemporaryFolder()
    private val context: Context by lazy {
        mock(Context::class.java).also { `when`(it.filesDir).thenReturn(work.root) }
    }
    private val session = ReportWriting.Session("reader") { true }
    private val kind = ReportWriting.Kind.NATAL

    @Test fun `an online open replaces the local report after support regenerates it`() = runBlocking {
        val facts = JSONObject().put("fixture", "online-refresh")
        val key = ReportWriting.keyFor(kind, facts)
        ReportWriting.save(context, kind, key, writing("Original", "r1"), session)
        val result = ReportWriting.fetchWithStore(context, kind, facts, session, online = true,
            cachedRequest = { known ->
                assertEquals("r1", known)
                ReportWriting.Result.Written(JSONObject().put("letter", "Repaired"), true, "r2")
            }, writeRequest = { error("Opening a saved report must never generate or charge") })
        assertEquals("Repaired", (result as ReportWriting.Result.Written).prose.getString("letter"))
        assertEquals("Repaired", ReportWriting.load(context, kind, key, session)?.prose?.getString("letter"))
        val again = ReportWriting.fetchWithStore(context, kind, facts, session, online = true,
            cachedRequest = { known -> assertEquals("r2", known); null },
            writeRequest = { error("No new generation") }) as ReportWriting.Result.Written
        assertEquals("r2", again.revision)
    }

    @Test fun `offline and unavailable refresh keep reports without revisions readable without generating`() = runBlocking {
        val facts = JSONObject().put("fixture", "offline-refresh")
        val key = ReportWriting.keyFor(kind, facts)
        ReportWriting.save(context, kind, key, writing("Saved before revisions"), session)
        val offline = ReportWriting.fetchWithStore(context, kind, facts, session, online = false,
            cachedRequest = { error("Offline opens cannot wait for network") },
            writeRequest = { error("No new generation") }) as ReportWriting.Result.Written
        assertEquals("Saved before revisions", offline.prose.getString("letter"))
        val unavailable = ReportWriting.fetchWithStore(context, kind, facts, session, online = true,
            cachedRequest = { known -> assertNull(known); null },
            writeRequest = { error("An outage cannot trigger generation") }) as ReportWriting.Result.Written
        assertEquals(offline.prose.toString(), unavailable.prose.toString())
    }

    @Test fun `an older report without an owner cannot open under a new account`() {
        val key = ReportWriting.keyFor(kind, JSONObject().put("fixture", "legacy"))
        File(work.root, "report_writing").apply { mkdirs() }
        File(work.root, "report_writing/${kind.wire}_$key.json").writeText(writing("Legacy").prose.toString())
        assertNull(ReportWriting.load(context, kind, key, session))
        ReportWriting.save(context, kind, key, writing("Owned"), session)
        val other = ReportWriting.Session("another reader") { true }
        assertNull(ReportWriting.load(context, kind, key, other))
        assertEquals("Owned", ReportWriting.load(context, kind, key, session)?.prose?.getString("letter"))
    }

    @Test fun `changing accounts while a request is pending discards the response`() = runBlocking {
        val facts = JSONObject().put("fixture", "account-change")
        var current = true
        val pending = ReportWriting.Session(session.owner) { current }
        val result = ReportWriting.fetchWithStore(context, kind, facts, pending, online = true,
            cachedRequest = { error("No saved copy") },
            writeRequest = {
                current = false
                writing("Late response")
            })
        assertSame(ReportWriting.Result.Unavailable, result)
        assertNull(ReportWriting.load(context, kind, ReportWriting.keyFor(kind, facts), session))
    }

    private fun writing(letter: String, revision: String? = null) =
        ReportWriting.Result.Written(JSONObject().put("letter", letter), cached = false, revision)
}
