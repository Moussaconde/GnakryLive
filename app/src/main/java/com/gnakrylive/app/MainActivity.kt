package com.gnakrylive.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.gnakrylive.app.ui.AppShell
import com.gnakrylive.app.ui.onboarding.EditPlacesScreen
import com.gnakrylive.app.ui.onboarding.OnboardingScreen
import com.gnakrylive.app.ui.theme.AppTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as App
        setContent {
            AppTheme {
                // Première ouverture, puis l'appli à onglets ; « mon quartier et mes lieux » par-dessus.
                var onboarded by remember { mutableStateOf(app.settings.onboarded) }
                var editing by rememberSaveable { mutableStateOf(false) }
                when {
                    !onboarded -> OnboardingScreen(onDone = { onboarded = true })
                    editing -> EditPlacesScreen(onDone = { editing = false })
                    else -> AppShell(onEditPlaces = { editing = true })
                }
            }
        }
    }
}
