package com.rishabh.holodash

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** Width of the caps label column; the hint lines up with the content column after it. */
private val LabelColumn = 148.dp

@Composable
fun SetupScreen(
    model: AppModel,
    mapsInstalled: Boolean,
    onDestination: (String) -> Unit,
    onStartLive: () -> Unit,
    onDemo: () -> Unit,
    onAllowMaps: () -> Unit,
) {
    var showSettings by remember { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    val search = { if (query.isNotBlank()) onDestination(query.trim()) }

    FactoryTheme {
        Box(
            Modifier.fillMaxSize().background(Factory.ground)
                .windowInsetsPadding(WindowInsets.displayCutout.union(WindowInsets.ime)),
        ) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(Modifier.widthIn(max = 820.dp).fillMaxWidth().padding(horizontal = 40.dp, vertical = 28.dp)) {
                    // Header: the name set large and light, the subtitle as a caps label, settings at the far edge.
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                        Column(Modifier.weight(1f)) {
                            Text("HoloDash", style = factoryText(40f, 200, tracking = -0.4f))
                            Spacer(Modifier.height(6.dp))
                            FactoryLabel("Heads-up display")
                        }
                        IconButton(onClick = { showSettings = true }) {
                            Icon(Icons.Outlined.Settings, "Settings", tint = ink(Factory.labelAlpha))
                        }
                    }

                    Spacer(Modifier.height(28.dp))

                    if (model.authDenied) {
                        CatalogEntry("Location", labelWidth = LabelColumn, labelTop = 14.dp) {
                            Spacer(Modifier.height(12.dp))
                            StateTag("Location off", Factory.over)
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "Location access is off. Enable it in Settings to show speed and guidance.",
                                style = factoryText(13f, 300, lineHeight = 19f),
                            )
                            Spacer(Modifier.height(12.dp))
                        }
                    }

                    // Destination: searched here, routed by Google Maps.
                    CatalogEntry("Destination", labelWidth = LabelColumn) {
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            placeholder = { Text("Search address or place", color = ink(Factory.contextAlpha)) },
                            trailingIcon = {
                                IconButton(onClick = search) { Icon(Icons.Outlined.Search, "Search", tint = Factory.ink) }
                            },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { search() }),
                            shape = FactoryControls.square,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Factory.ink,
                                unfocusedTextColor = Factory.ink,
                                focusedBorderColor = Factory.ink,
                                unfocusedBorderColor = ink(Factory.contextAlpha),
                                cursorColor = Factory.ink,
                                focusedContainerColor = Factory.ground,
                                unfocusedContainerColor = Factory.ground,
                            ),
                        )
                        Spacer(Modifier.height(14.dp))
                        MapsStatus(model, mapsInstalled, onAllowMaps)
                        Spacer(Modifier.height(8.dp))
                    }

                    CatalogEntry("Start", labelWidth = LabelColumn) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            StartButton("Start", strong = true, Modifier.weight(1f), onStartLive)
                            StartButton("Demo mode", strong = false, Modifier.weight(1f), onDemo)
                        }
                    }

                    Spacer(Modifier.height(16.dp))
                    Text(
                        "Place the phone screen-up on the dash, then angle the acrylic sheet ~45° above it.",
                        Modifier.padding(start = LabelColumn),
                        style = factoryText(12f, 300, ink(Factory.labelAlpha), lineHeight = 18f),
                    )
                }
            }
        }
        if (showSettings) SettingsDialog(model, onDismiss = { showSettings = false })
    }
}

/** The one Android-only line: where directions come from and whether HoloDash may read them. */
@Composable
private fun MapsStatus(model: AppModel, mapsInstalled: Boolean, onAllowMaps: () -> Unit) {
    val note = factoryText(12f, 300, ink(Factory.labelAlpha), lineHeight = 18f)
    when {
        !mapsInstalled -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            StateTag("Maps not installed", Factory.over)
            Text("Directions come from Google Maps, which isn't installed. Speed and limit still work.", style = note)
        }
        !model.mapsAccess -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                StateTag("Maps access off", Factory.over, Modifier.weight(1f))
                OutlinedButton(
                    onClick = onAllowMaps,
                    modifier = Modifier.heightIn(min = 48.dp),
                    shape = FactoryControls.square,
                    border = FactoryControls.outline(strong = true),
                    colors = FactoryControls.outlinedButtonColors(),
                    contentPadding = PaddingValues(horizontal = 20.dp),
                ) { FactoryLabel("Allow", color = Factory.ink) }
            }
            Text("To show directions, HoloDash needs to read Google Maps' navigation notification.", style = note)
        }
        else -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            StateTag("Maps access on", Factory.within)
            Text("Directions come from Google Maps. Search here, or start navigating in Maps and come back.", style = note)
        }
    }
}

@Composable
private fun StartButton(title: String, strong: Boolean, modifier: Modifier, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 56.dp),
        shape = FactoryControls.square,
        border = FactoryControls.outline(strong),
        colors = FactoryControls.outlinedButtonColors(),
        contentPadding = PaddingValues(horizontal = 16.dp),
    ) {
        Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = factoryText(13f, 400, tracking = 0.4f))
    }
}
