package com.rishabh.holodash

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlin.math.roundToInt

// Same sections and facts as the iOS Settings sheet, set as a Factory catalogue: a caps label column on the
// left, Material 3 controls on the right, one hairline per section. System Back closes it.

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsDialog(model: AppModel, onDismiss: () -> Unit) {
    val context = LocalContext.current
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        // The dialog has its own window; keep the status and navigation bars hidden there too.
        val dialogWindow = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect {
            dialogWindow?.let { w ->
                WindowCompat.getInsetsController(w, w.decorView).apply {
                    systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    hide(WindowInsetsCompat.Type.systemBars())
                }
            }
        }
        FactoryTheme {
            Column(Modifier.fillMaxSize().background(Factory.ground).windowInsetsPadding(WindowInsets.displayCutout)) {
                TopAppBar(
                    title = { Text("Settings", style = factoryText(22f, 300)) },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) { Icon(Icons.Outlined.Close, "Close settings") }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Factory.ground,
                        scrolledContainerColor = Factory.ground,
                        titleContentColor = Factory.ink,
                        navigationIconContentColor = Factory.ink,
                    ),
                    windowInsets = WindowInsets(0, 0, 0, 0),
                )
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 40.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Column(Modifier.widthIn(max = 720.dp).fillMaxWidth().padding(top = 8.dp)) {
                        Section("Navigation") {
                            ActionRow("Change destination") { onDismiss(); model.stop() }
                            ActionRow("Demo mode") { onDismiss(); model.startDemo() }
                        }

                        Section("Display", footer = "Full brightness keeps the screen at maximum, day and night, so the reflection shows on the acrylic. Off, it dims after sunset.") {
                            Row(Modifier.rowFrame(), verticalAlignment = Alignment.CenterVertically) {
                                Text("Units", Modifier.weight(1f), style = body())
                                Choice(listOf("km/h", "mph"), if (model.useMph) 1 else 0, Modifier.width(216.dp)) { model.useMph = it == 1 }
                            }
                            ToggleRow("Mirror for reflection", model.mirrored) { model.mirrored = it }
                            ToggleRow("Full brightness", model.fullBrightness) { model.fullBrightness = it }
                            ToggleRow("Keep screen awake", model.keepAwake) { model.keepAwake = it }
                        }

                        Section("Look", footer = "Auto switches at sunset and sunrise where you are.") {
                            Spacer(Modifier.height(4.dp))
                            Choice(
                                listOf("Auto", "Day", "Night"),
                                AppModel.Look.entries.indexOf(model.look),
                                Modifier.fillMaxWidth(),
                            ) { model.look = AppModel.Look.entries[it] }
                            if (model.look == AppModel.Look.AUTO) {
                                Spacer(Modifier.height(12.dp))
                                Text(if (model.night) "Now showing night" else "Now showing day", style = body())
                            }
                        }

                        Section("Alerts") {
                            val sliderColors = FactoryControls.sliderColors()
                            val sliderTouch = remember { MutableInteractionSource() }
                            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("Over-limit margin", Modifier.weight(1f), style = body())
                                Text("+${model.overThreshold}", style = factoryText(28f, 200))
                                Spacer(Modifier.width(8.dp))
                                FactoryLabel(if (model.useMph) "mph" else "km/h")
                            }
                            Slider(
                                value = model.overThreshold.toFloat(),
                                onValueChange = { model.overThreshold = it.roundToInt() },
                                valueRange = 0f..10f,
                                steps = 9,
                                colors = sliderColors,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                interactionSource = sliderTouch,
                                // A hairline track and a thin bar thumb, instead of Material's thick filled track.
                                thumb = {
                                    SliderDefaults.Thumb(
                                        interactionSource = sliderTouch,
                                        colors = sliderColors,
                                        thumbSize = DpSize(3.dp, 32.dp),
                                    )
                                },
                                track = { state ->
                                    SliderDefaults.Track(
                                        sliderState = state,
                                        modifier = Modifier.height(4.dp),
                                        colors = sliderColors,
                                        thumbTrackGapSize = 5.dp,
                                        trackInsideCornerSize = 0.dp,
                                    )
                                },
                            )
                        }

                        Section(
                            "Directions",
                            footer = "Directions come from Google Maps' navigation notification. HoloDash reads only that one notification.",
                        ) {
                            Row(
                                Modifier.clickable(role = Role.Button) { openListenerSettings(context) }.rowFrame(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Google Maps access", Modifier.weight(1f), style = body())
                                if (model.mapsAccess) StateTag("On", Factory.within) else StateTag("Off", Factory.over)
                                Icon(
                                    Icons.AutoMirrored.Outlined.KeyboardArrowRight, null,
                                    Modifier.padding(start = 8.dp), tint = ink(Factory.labelAlpha),
                                )
                            }
                        }

                        Section("Accessibility", footer = "Reduce Motion follows Remove animations in Android's accessibility settings.") {
                            ToggleRow("Larger HUD text", model.largeText) { model.largeText = it }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun body() = factoryText(15f, 300)

/** A full width row at least 56 dp tall, so every row is a comfortable touch target. */
private fun Modifier.rowFrame() = this.fillMaxWidth().heightIn(min = 56.dp)

@Composable
private fun Section(title: String, footer: String? = null, content: @Composable ColumnScope.() -> Unit) {
    CatalogEntry(title, Modifier.padding(bottom = 20.dp)) {
        content()
        if (footer != null) {
            Spacer(Modifier.height(8.dp))
            Text(footer, style = factoryText(12f, 300, ink(Factory.labelAlpha), lineHeight = 18f))
        }
    }
}

@Composable
private fun ActionRow(label: String, onClick: () -> Unit) {
    Row(Modifier.clickable(role = Role.Button, onClick = onClick).rowFrame(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = body())
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = ink(Factory.labelAlpha))
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.toggleable(value = checked, role = Role.Switch, onValueChange = onChange).rowFrame(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(label, Modifier.weight(1f), style = body())
        // The row handles the tap so the whole line is the target; the switch only shows the state.
        Switch(checked, onCheckedChange = null, colors = FactoryControls.switchColors())
    }
}

@Composable
private fun Choice(options: List<String>, selected: Int, modifier: Modifier = Modifier, onSelect: (Int) -> Unit) {
    SingleChoiceSegmentedButtonRow(modifier.heightIn(min = 48.dp)) {
        options.forEachIndexed { i, label ->
            SegmentedButton(
                selected = i == selected,
                onClick = { onSelect(i) },
                shape = SegmentedButtonDefaults.itemShape(i, options.size, FactoryControls.square),
                colors = FactoryControls.segmentedColors(),
                icon = {},
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis, style = factoryText(13f, 400, Color.Unspecified, tracking = 0.4f)) }
        }
    }
}
