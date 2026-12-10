package com.gnakrylive.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.gnakrylive.app.ui.map.MapScreen
import com.gnakrylive.app.ui.onboarding.EditPlacesScreen
import com.gnakrylive.app.ui.onboarding.OnboardingScreen
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gnakrylive.app.ui.theme.AppTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as App
        setContent {
            AppTheme {
                // Navigation volontairement minimale (3 écrans au MVP : accueil, carte, mes lieux).
                var onboarded by remember { mutableStateOf(app.settings.onboarded) }
                var editing by rememberSaveable { mutableStateOf(false) }
                when {
                    !onboarded -> OnboardingScreen(onDone = { onboarded = true })
                    editing -> EditPlacesScreen(onDone = { editing = false })
                    // Clé = quartier : la carte se recentre et se recalcule après une modification.
                    else -> MapScreen(vm = viewModel(key = "map:" + app.settings.quartier), onEditPlaces = { editing = true })
                }
            }
        }
    }
}
