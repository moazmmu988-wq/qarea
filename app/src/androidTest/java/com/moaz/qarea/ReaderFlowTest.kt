package com.moaz.qarea

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class ReaderFlowTest {

    private val dev: UiDevice
        get() = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())

    private fun shot(name: String) {
        val dir = InstrumentationRegistry.getInstrumentation().targetContext.filesDir
        dev.takeScreenshot(File(dir, name))
        Thread.sleep(400)
    }

    private fun launch(capture: Boolean = false) {
        dev.executeShellCommand("am start -W -n com.moaz.qarea/.MainActivity")
        if (capture) {
            Thread.sleep(450)
            shot("00_splash.png")
        }
        Thread.sleep(2200)
        val intro = dev.wait(Until.findObject(By.desc("intro-done")), 5000)
        if (intro != null) {
            if (capture) shot("00b_intro.png")
            intro.click()
            Thread.sleep(1200)
        }
    }

    private fun readerPage(): Int {
        val obj = dev.findObject(By.descStartsWith("reader:")) ?: return -1
        val d = obj.contentDescription ?: return -1
        return d.removePrefix("reader:").substringBefore("/").toIntOrNull() ?: -1
    }

    private fun scrollToCard(id: String): UiObject2? {
        var found = dev.findObject(By.desc("book:$id"))
        var tries = 0
        while (found == null && tries < 14) {
            dev.swipe(dev.displayWidth / 2, (dev.displayHeight * 0.78f).toInt(), dev.displayWidth / 2, (dev.displayHeight * 0.32f).toInt(), 20)
            Thread.sleep(500)
            found = dev.findObject(By.desc("book:$id"))
            tries++
        }
        return found
    }

    @Test
    fun step1_readAndScreenshot() {
        launch(capture = true)
        val card = dev.wait(Until.findObject(By.desc("book:91486168")), 25_000)
        assertNotNull("catalogue did not show the first card", card)
        shot("01_catalogue.png")

        dev.findObject(By.desc("book:91486168")).click()
        val reader = dev.wait(Until.findObject(By.descStartsWith("reader:")), 240_000)
        assertNotNull("reader never opened (download may have failed)", reader)
        Thread.sleep(3000)
        shot("02_reader_page1.png")

        val w = dev.displayWidth
        val h = dev.displayHeight
        repeat(3) {
            dev.swipe((w * 0.25).toInt(), h / 2, (w * 0.75).toInt(), h / 2, 25)
            Thread.sleep(1500)
        }
        val afterForward = readerPage()
        assertTrue("pages did not advance, page=$afterForward", afterForward >= 4)
        shot("03_reader_page4.png")

        dev.swipe((w * 0.75).toInt(), h / 2, (w * 0.25).toInt(), h / 2, 25)
        Thread.sleep(1500)
        val afterBack = readerPage()
        assertTrue("back turn failed, page=$afterBack", afterBack == afterForward - 1)
        shot("04_reader_after_back.png")

        dev.pressBack()
        Thread.sleep(2000)
        val prog = dev.wait(Until.findObject(By.descStartsWith("progress:91486168:")), 15_000)
        assertNotNull("catalogue did not show reading progress", prog)
        shot("05_catalogue_progress.png")
    }

    @Test
    fun step2_resume() {
        launch()
        val card = dev.wait(Until.findObject(By.desc("book:91486168")), 25_000)
        assertNotNull("catalogue did not show the first card", card)
        dev.findObject(By.desc("book:91486168")).click()
        val reader = dev.wait(Until.findObject(By.descStartsWith("reader:")), 180_000)
        assertNotNull("reader never reopened", reader)
        Thread.sleep(3000)
        val page = readerPage()
        assertTrue("did not resume, opened at page=$page", page >= 2)
        shot("06_resume_after_restart.png")
    }

    @Test
    fun step3_secondBook() {
        launch()
        if (dev.findObject(By.descStartsWith("reader:")) != null) {
            dev.pressBack()
            Thread.sleep(1500)
        }
        val card = scrollToCard("63817174")
        assertNotNull("second book card not found", card)
        card!!.click()
        val reader = dev.wait(Until.findObject(By.descStartsWith("reader:")), 240_000)
        assertNotNull("second book did not open", reader)
        Thread.sleep(3000)
        val page = readerPage()
        assertTrue("second book opened at bad page=$page", page >= 1)
        shot("07_second_book.png")
        dev.swipe((dev.displayWidth * 0.25).toInt(), dev.displayHeight / 2, (dev.displayWidth * 0.75).toInt(), dev.displayHeight / 2, 25)
        Thread.sleep(1500)
        shot("08_second_book_page2.png")
    }
}
