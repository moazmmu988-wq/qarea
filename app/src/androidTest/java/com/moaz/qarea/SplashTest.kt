package com.moaz.qarea

import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Proves the launch motion: the frames themselves, the hold until the shelf is
 * really ready (with a deliberately slowed load), and the reduced-motion path.
 */
@RunWith(AndroidJUnit4::class)
class SplashTest {

    private val dev: UiDevice
        get() = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())

    private fun shot(name: String) {
        dev.takeScreenshot(File(InstrumentationRegistry.getInstrumentation().targetContext.filesDir, name))
    }

    private fun animationsOn() {
        dev.executeShellCommand("settings put global animator_duration_scale 1.0")
        dev.executeShellCommand("settings put global window_animation_scale 1.0")
        dev.executeShellCommand("settings put global transition_animation_scale 1.0")
    }

    // Never force-stop from inside the test: the instrumentation runs in the app
    // process, so that kills the test itself. CLEAR_TASK gives a fresh activity
    // with the new extras instead.
    private fun launchHarness(loadMs: Long, freezeAt: Long?) {
        val extra = if (freezeAt != null) "--el freezeAtMs $freezeAt" else ""
        dev.executeShellCommand("am start -W -f 0x10008000 -n com.moaz.qarea/.SplashHarness --el loadMs $loadMs $extra")
        Thread.sleep(400)
    }

    /** One photograph per stage of the timeline, pinned so each frame is exact. */
    @Test
    fun frames() {
        animationsOn()
        for (t in longArrayOf(900, 1500, 2200, 3000, 3600, 4300, 6000)) {
            launchHarness(loadMs = 120_000, freezeAt = t)
            assertNotNull("splash missing at ${t}ms", dev.wait(Until.findObject(By.desc("splash-stage")), 6000))
            shot("splash_${t}ms.png")
        }
    }

    /** The load is deliberately slowed to 9s: the splash must hold, not vanish. */
    @Test
    fun holdsUntilLoaded() {
        animationsOn()
        val t0 = SystemClock.elapsedRealtime()
        launchHarness(loadMs = 9_000, freezeAt = null)
        fun at(ms: Long, name: String) {
            val left = ms - (SystemClock.elapsedRealtime() - t0)
            if (left > 0) Thread.sleep(left)
            shot(name)
        }
        at(1_200, "hold_1_2s.png")
        at(3_000, "hold_3_0s.png")
        at(5_000, "hold_5_0s.png")
        at(7_500, "hold_7_5s.png")
        assertNotNull("splash vanished before the load finished", dev.findObject(By.desc("splash-stage")))
        assertNull("handover happened before the load finished", dev.findObject(By.desc("harness-loaded")))
        val loaded = dev.wait(Until.findObject(By.desc("harness-loaded")), 15_000)
        assertNotNull("splash never handed over after the load finished", loaded)
        shot("hold_after_load.png")
        assertNull("splash still on screen after handover", dev.findObject(By.desc("splash-stage")))
    }

    /** Animator scale 0: straight to the end state, and still holding for the load. */
    @Test
    fun reducedMotion() {
        dev.executeShellCommand("settings put global animator_duration_scale 0.0")
        launchHarness(loadMs = 6_000, freezeAt = null)
        Thread.sleep(500)
        shot("reduced_0_5s.png")
        assertNotNull("splash not on screen in reduced motion", dev.findObject(By.desc("splash-stage")))
        assertNotNull("end state not reached immediately", dev.wait(Until.findObject(By.text("طلل")), 3000))
        assertNull("reduced motion did not hold for the load", dev.findObject(By.desc("harness-loaded")))
        animationsOn()
    }

    /** The real app: splash until the shelf, then the designer chip on top of it. */
    @Test
    fun realAppHoldsForShelf() {
        animationsOn()
        val t0 = SystemClock.elapsedRealtime()
        dev.executeShellCommand("am start -W -f 0x10008000 -n com.moaz.qarea/.MainActivity")
        shot("app_1_splash_mid.png")
        Thread.sleep(1_200)
        assertNotNull("splash gone before the motion ended", dev.findObject(By.desc("splash-stage")))
        assertNull("shelf appeared before the splash finished", dev.findObject(By.desc("book:91486168")))

        val gone = dev.wait(Until.gone(By.desc("splash-stage")), 25_000)
        assertTrue("splash never handed over to the app", gone)
        val handover = SystemClock.elapsedRealtime() - t0
        assertTrue("splash handed over too early: ${handover}ms", handover >= 4_200)
        shot("app_2_after_splash.png")

        // The intro is first-run only; earlier steps in this run may already have seen it.
        val intro = dev.findObject(By.desc("intro-done"))
        if (intro != null) {
            intro.click()
            Thread.sleep(900)
        }

        val card = dev.wait(Until.findObject(By.desc("book:91486168")), 25_000)
        assertNotNull("shelf never appeared", card)
        shot("app_3_shelf.png")
        Thread.sleep(1_200)
        shot("app_4_shelf_chip.png")
        assertNotNull("designer chip missing from the shelf", dev.findObject(By.desc("designer-chip")))
    }

    /** Diagnostic: bundled Amiri vs bold vs platform default, same word, same size. */
    @Test
    fun fontDiag() {
        animationsOn()
        dev.executeShellCommand("am start -W -f 0x10008000 -n com.moaz.qarea/.SplashHarness --ez diag true")
        assertNotNull("diag screen missing", dev.wait(Until.findObject(By.desc("font-diag")), 8000))
        Thread.sleep(600)
        shot("font_diag.png")
    }
}