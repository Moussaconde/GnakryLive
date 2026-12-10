package com.gnakrylive.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.gnakrylive.app.ui.map.MapScreen
import com.gnakrylive.app.ui.onboarding.OnboardingScreen
import com.gnakrylive.app.ui.theme.AppTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as App
        setContent {
            AppTheme {
                // Navigation volontairement minimale (2 écrans au MVP).
                var onboarded by remember { mutableStateOf(app.settings.onboarded) }
                if (onboarded) MapScreen() else OnboardingScreen(onDone = { onboarded = true })
            }
        }
    }
}
