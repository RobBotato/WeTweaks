package dev.wetweaks.client.onlyplace

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import dev.wetweaks.client.WeTweaksConfig
import org.polyfrost.oneconfig.api.config.v1.Property
import org.polyfrost.oneconfig.api.config.v1.Visualizer
import org.polyfrost.oneconfig.api.ui.v1.ExperimentalOneConfigUiApi
import org.polyfrost.oneconfig.api.ui.v1.components.ControlSize
import org.polyfrost.oneconfig.api.ui.v1.components.ControlStyle
import org.polyfrost.oneconfig.api.ui.v1.components.IconButton
import org.polyfrost.oneconfig.api.ui.v1.components.NumberField
import org.polyfrost.oneconfig.api.ui.v1.components.Text
import org.polyfrost.oneconfig.api.ui.v1.components.TextButton
import org.polyfrost.oneconfig.api.ui.v1.components.TextField
import org.polyfrost.oneconfig.api.ui.v1.theme.OneConfigTheme

/**
 * The OnlyPlace spot list inside the OnlyPlace dropdown: the current world's spots, each with a
 * name, x/y/z, press length and a delete button, plus "Add spot at my position".
 *
 * Built from OneConfig's own controls so it looks like the rest of the card. Those controls are
 * marked experimental, so if a OneConfig update changes them ([OneConfigUiCompat]) a plain notice
 * is drawn instead; OnlyPlace itself keeps working either way.
 */
object SpotListVisualizer : Visualizer {
    private val COORD_WIDTH = 76.dp
    private val PRESS_WIDTH = 92.dp
    private val DELETE_WIDTH = 32.dp
    private val GAP = 6.dp

    @Composable
    override fun visualize(prop: Property<*>) {
        if (!OneConfigUiCompat.available) {
            BasicText(
                "The spot list can't be shown with this OneConfig version. OnlyPlace still works; " +
                    "spots can be added and removed in game with the edit key.",
                style = TextStyle(color = Color(0xFFE0A030)),
            )
            return
        }
        SpotList()
    }

    @OptIn(ExperimentalOneConfigUiApi::class)
    @Composable
    private fun SpotList() {
        // Reading the revision makes this redraw whenever a spot is added, changed or removed.
        OnlyPlaceSpots.revision
        val world = OnlyPlaceSpots.currentWorld()
        val caption = OneConfigTheme.typography.caption

        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(GAP)) {
            if (world == null) {
                Text("Join a world to see and add its spots. Each world and server has its own list.", style = caption)
                return@Column
            }
            val spots = OnlyPlaceSpots.spotsHere()

            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    when (spots.size) {
                        0 -> "No spots in this world yet."
                        1 -> "1 spot in this world"
                        else -> "${spots.size} spots in this world"
                    },
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    "Add spot at my position",
                    onClick = { OnlyPlaceSpots.addAtPlayer(WeTweaksConfig.OnlyPlace.newSpotPressMs) },
                    style = ControlStyle.Secondary,
                    size = ControlSize.Compact,
                )
            }

            if (spots.isEmpty()) {
                Text(
                    "Add the block your feet are in with the button above, or press the edit key in game " +
                        "and left-click blocks.",
                    style = caption,
                )
                return@Column
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(GAP)) {
                Text("Name", Modifier.weight(1f), style = caption)
                Text("X", Modifier.width(COORD_WIDTH), style = caption)
                Text("Y", Modifier.width(COORD_WIDTH), style = caption)
                Text("Z", Modifier.width(COORD_WIDTH), style = caption)
                Text("Press", Modifier.width(PRESS_WIDTH), style = caption)
                Spacer(Modifier.width(DELETE_WIDTH))
            }

            for (spot in spots) {
                key(System.identityHashCode(spot)) {
                    SpotRow(world, spot)
                }
            }
        }
    }

    @OptIn(ExperimentalOneConfigUiApi::class)
    @Composable
    private fun SpotRow(world: String, spot: Spot) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(GAP),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextField(
                spot.name,
                onValueChange = { spot.name = it; OnlyPlaceSpots.changed() },
                modifier = Modifier.weight(1f),
                placeholder = dimensionName(spot.dimension)?.let { "Unnamed ($it)" } ?: "Unnamed",
                size = ControlSize.Compact,
                maxLength = 32,
            )
            CoordField(spot.x) { spot.x = it }
            CoordField(spot.y, 0f..255f) { spot.y = it }
            CoordField(spot.z) { spot.z = it }
            NumberField(
                spot.pressMs.toFloat(),
                onValueChange = {
                    spot.pressMs = it.toInt().coerceIn(OnlyPlaceSpots.MIN_PRESS_MS, OnlyPlaceSpots.MAX_PRESS_MS)
                    OnlyPlaceSpots.changed()
                },
                range = OnlyPlaceSpots.MIN_PRESS_MS.toFloat()..OnlyPlaceSpots.MAX_PRESS_MS.toFloat(),
                step = 5f,
                unit = "ms",
                size = ControlSize.Compact,
                width = PRESS_WIDTH,
            )
            IconButton(
                "trash",
                contentDescription = "Delete spot",
                onClick = { OnlyPlaceSpots.remove(world, spot) },
                size = ControlSize.Compact,
                danger = true,
            )
        }
    }

    @OptIn(ExperimentalOneConfigUiApi::class)
    @Composable
    private fun CoordField(value: Int, range: ClosedFloatingPointRange<Float>? = null, set: (Int) -> Unit) {
        NumberField(
            value.toFloat(),
            onValueChange = { set(it.toInt()); OnlyPlaceSpots.changed() },
            range = range,
            size = ControlSize.Compact,
            width = COORD_WIDTH,
        )
    }

    private fun dimensionName(dimension: Int): String? = when (dimension) {
        -1 -> "Nether"
        1 -> "End"
        else -> null
    }
}
