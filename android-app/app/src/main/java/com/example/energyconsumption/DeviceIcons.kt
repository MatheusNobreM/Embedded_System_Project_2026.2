package com.example.energyconsumption

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.ui.graphics.vector.ImageVector

/** O EnergyTrack desta bancada apresenta um único equipamento: a lâmpada. */
enum class DeviceType(val label: String) { LIGHT("Lâmpada") }
fun deviceIconFor(type: DeviceType): ImageVector = Icons.Filled.Lightbulb
