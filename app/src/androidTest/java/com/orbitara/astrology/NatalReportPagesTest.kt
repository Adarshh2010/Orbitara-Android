package com.orbitara.astrology

import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.orbitara.astrology.data.LocalNatalChart
import com.orbitara.astrology.data.UserProfile
import com.orbitara.astrology.utils.ChartPrintRenderer
import com.orbitara.astrology.utils.NatalReportExport
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** The natal report is sold as a multi-page PDF; a cover-only file is a broken purchase. */
@RunWith(AndroidJUnit4::class)
class NatalReportPagesTest {
    @Test
    fun natalReportIsTheCoverPlusTheWrittenReading() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val profiles = listOf(
            UserProfile(name = "Adarsh", birthDay = 12, birthMonth = 3, birthYear = "1999", birthTime = "06:30", birthPlace = "Mumbai, India"),
            UserProfile(name = "Mira", birthDay = 2, birthMonth = 11, birthYear = "1988", birthTime = "", birthPlace = "London, UK"),
        )
        for (profile in profiles) {
            val chart = LocalNatalChart.castForProfile(profile)
            val reading = NatalReportExport.buildReading(context, profile, chart)
            Log.i("NatalPages", "${profile.name}: reading=${reading != null} library=${reading?.libraryDocument != null}")
            assertNotNull("${profile.name}: no reading could be built", reading)
            val spec = NatalReportExport.spec(profile, chart, "western", 19.07, 72.87)!!
            val file = ChartPrintRenderer.exportPdf(context, spec, reading)!!
            val pages = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { PdfRenderer(it).use { r -> r.pageCount } }
            Log.i("NatalPages", "${profile.name}: $pages pages")
            assertTrue("${profile.name}: only $pages page(s)", pages >= 12)
        }
    }
}
