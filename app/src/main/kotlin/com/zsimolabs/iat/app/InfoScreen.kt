package com.zsimolabs.iat.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

/** The arrow that goes back, at the start of a bar. */
@Composable
fun BackButton(strings: Strings, onBack: () -> Unit) {
    IconButton(onClick = onBack, modifier = Modifier.testTag("back")) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.back)
    }
}

/** What the IAT is, what the chosen test measures ([aboutTest], from its file), how the test works, the sources and the licence. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InfoScreen(strings: Strings, aboutTest: String?, onBack: () -> Unit) {
    var showsLicence by remember { mutableStateOf(false) }
    val link = MaterialTheme.colorScheme.primary
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.info, maxLines = 1) },
                navigationIcon = { BackButton(strings, onBack) },
                actions = {
                    TextButton(onClick = { showsLicence = true }, modifier = Modifier.testTag("eula")) { Text(strings.licence) }
                },
            )
        },
    ) { inner ->
        Box(Modifier.fillMaxSize().padding(inner).verticalScroll(rememberScrollState()).testTag("infoPage"), Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 700.dp).fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(strings.about)
                aboutTest?.let { Text(it) }

                Heading(strings.howItWorksTitle, Modifier.padding(top = 8.dp))
                for (paragraph in strings.howItWorks) Text(paragraph)
                Text(annotated(strings.moreInfo, link))

                Heading(strings.referencesTitle, Modifier.padding(top = 8.dp))
                for (reference in strings.references) {
                    Row(Modifier.height(IntrinsicSize.Min)) {
                        Box(Modifier.width(3.dp).fillMaxHeight().background(MaterialTheme.colorScheme.outlineVariant))
                        Text(annotated(reference, link), Modifier.padding(start = 12.dp), style = MaterialTheme.typography.bodyMedium)
                    }
                }

                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                Text(annotated(strings.openSource, link))
                Text(annotated(strings.feedback, link))
                // For someone who has no account there: the address opens the device's own mail app.
                Text(annotated(strings.contact, link))
                // What a report of a problem should say: which version this is.
                ProjectLine(strings)
                Text(
                    "${strings.appVersion} ${Device.app.version} (${Device.app.build})",
                    Modifier.testTag("appVersion"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
    if (showsLicence) {
        AlertDialog(
            onDismissRequest = { showsLicence = false },
            title = { Text(strings.licenceTitle) },
            text = { Text(strings.licenceText, Modifier.verticalScroll(rememberScrollState()), style = MaterialTheme.typography.bodySmall) },
            confirmButton = { TextButton(onClick = { showsLicence = false }) { Text(strings.ok) } },
        )
    }
}
