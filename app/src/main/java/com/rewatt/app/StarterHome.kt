package com.rewatt.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.rewatt.app.core.installedModules

/** Temporary home screen that lists the modules added so far. Step 6 replaces it with the real screens. */
@Composable
fun StarterHome(top: @Composable () -> Unit = {}) {
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        top()
        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium)
        Text("${installedModules.size} of 6 modules added")
        installedModules.forEach { Text("\u2713 $it") }
    }
}
