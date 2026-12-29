package com.spinsnap.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import com.spinsnap.app.ui.theme.SpinSnapTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            SpinSnapTheme {
                val container = remember { SpinSnapContainer(applicationContext) }
                DisposableEffect(Unit) {
                    onDispose { container.dispose() }
                }
                SpinSnapApp(container)
            }
        }
    }
}
