package com.gnakrylive.app.ui.onboarding

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gnakrylive.app.App
import com.gnakrylive.app.R
import com.gnakrylive.app.work.Schedules

/**
 * Première ouverture (version courte) : quartier, accord pour la mesure réseau,
 * permissions. TODO(MVP) : choix du quartier dans une liste + favoris (maison/travail/boutique).
 */
@Composable
fun OnboardingScreen(onDone: () -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext as App
    var quartier by rememberSaveable { mutableStateOf(app.settings.quartier.orEmpty()) }
    var measure by rememberSaveable { mutableStateOf(true) }

    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { }

    Column(
        Modifier.fillMaxSize().safeDrawingPadding().padding(20.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("📍 " + stringResource(R.string.onboarding_title), style = MaterialTheme.typography.titleLarge)

        OutlinedTextField(
            value = quartier,
            onValueChange = { quartier = it },
            label = { Text(stringResource(R.string.onboarding_quartier)) },
            placeholder = { Text(stringResource(R.string.onboarding_quartier_hint)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        OutlinedButton(
            onClick = {
                val perms = buildList {
                    add(Manifest.permission.ACCESS_COARSE_LOCATION)
                    add(Manifest.permission.ACCESS_FINE_LOCATION)
                    if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
                }
                permissions.launch(perms.toTypedArray())
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("📍 " + stringResource(R.string.onboarding_location)) }

        Text("📶 " + stringResource(R.string.onboarding_measure_title), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.onboarding_measure_body), style = MaterialTheme.typography.bodyLarge)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Switch(checked = measure, onCheckedChange = { measure = it })
            Text(stringResource(R.string.onboarding_measure_yes))
        }

        Button(
            onClick = {
                app.settings.quartier = quartier.trim().ifEmpty { null }
                app.settings.networkMeasureConsent = measure
                if (measure) Schedules.enableNetworkMeasure(context) else Schedules.disableNetworkMeasure(context)
                app.settings.onboarded = true
                onDone()
            },
            modifier = Modifier.fillMaxWidth().height(64.dp),
        ) { Text(stringResource(R.string.onboarding_start)) }
    }
}
