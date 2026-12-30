package com.moaz.qarea

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.delay

/**
 * Debug-only harness: the real [SplashScreen], with the load slowed down and the
 * timeline optionally frozen, so the instrumented tests can photograph frames and
 * prove that the splash holds until the shelf is ready.
 *
 * extras: loadMs (long, default 9000), freezeAtMs (long, -1 = run live)
 */
class SplashHarness : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val loadMs = intent.getLongExtra("loadMs", 9000L)
        val freeze = intent.getLongExtra("freezeAtMs", -1L).takeIf { it >= 0L }
        setContent { Harness(loadMs, freeze) }
    }
}

@Composable
private fun Harness(loadMs: Long, freeze: Long?) {
    var loaded by remember { mutableStateOf(false) }
    var done by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(loadMs)
        loaded = true
    }
    if (!done) {
        SplashScreen(loaded = loaded, frozenAtMs = freeze, onFinished = { done = true })
    } else {
        Box(
            Modifier
                .fillMaxSize()
                .background(Ink)
                .semantics { contentDescription = "harness-loaded" },
            contentAlignment = Alignment.Center
        ) {
            Text("loaded", color = Cream)
        }
    }
}
