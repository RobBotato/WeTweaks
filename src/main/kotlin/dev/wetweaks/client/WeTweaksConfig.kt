package dev.wetweaks.client

import dev.wetweaks.client.onlyplace.OnlyPlaceEdit
import dev.wetweaks.client.onlyplace.SpotListVisualizer
import org.polyfrost.oneconfig.api.config.v1.Config
import org.polyfrost.oneconfig.api.config.v1.Properties
import org.polyfrost.oneconfig.api.config.v1.annotations.Accordion
import org.polyfrost.oneconfig.api.config.v1.annotations.Dropdown
import org.polyfrost.oneconfig.api.config.v1.annotations.Info
import org.polyfrost.oneconfig.api.config.v1.annotations.Keybind
import org.polyfrost.oneconfig.api.config.v1.annotations.Primary
import org.polyfrost.oneconfig.api.config.v1.annotations.Slider
import org.polyfrost.oneconfig.api.config.v1.annotations.Switch
import org.polyfrost.oneconfig.api.platform.v1.Platform
import org.polyfrost.oneconfig.api.ui.v1.keybind.BindNotInScreen
import org.polyfrost.oneconfig.api.ui.v1.keybind.KeybindHelper
import org.polyfrost.oneconfig.api.ui.v1.keybind.KeybindManager
import org.polyfrost.oneconfig.api.ui.v1.keybind.OneConfigKeybind

/**
 * WeTweaks's own OneConfig card. Each feature is a dropdown (accordion) with its on/off switch in
 * the header. Mixins read the values directly, e.g. `WeTweaksConfig.FastPlace.INSTANCE.getEnabled()`.
 *
 * The nested objects keep their values in static fields (Kotlin objects), so the instance OneConfig
 * creates for each accordion and our own `INSTANCE` read and write the same values.
 */
object WeTweaksConfig : Config("wetweaks.json", "assets/wetweaks/icon.png", "WeTweaks", Category.QOL) {

    // Shown at the top of the card only when the installed EvergreenHUD isn't supported by this
    // WeTweaks (see EvergreenCompat). Its text is filled in at runtime with the actual versions.
    @Info(
        title = "EvergreenHUD version not supported",
        icon = "assets/oneconfig/ico/warning.svg",
        subcategory = "Compatibility",
    )
    var compatibilityWarning = false

    @Accordion(title = "NoJumpDelay", subcategory = "Features", collapsed = true)
    object NoJumpDelay {
        @Primary
        @Switch(
            title = "NoJumpDelay",
            description = "Removes the 10-tick jump delay while jump is held, so you jump again as soon as you land.",
        )
        var enabled = false

        @Keybind(title = "Toggle Key", description = "Turns NoJumpDelay on or off.")
        var toggleKey: OneConfigKeybind = KeybindHelper.builder().key(Platform.compatibility().keys().keyB).build()

        @Slider(
            title = "Tap Pulse Duration (ms)",
            description = "How long the spacebar flashes per jump in tapped mode (headhits, slab boosts).",
            min = 0F, max = 100F, step = 1F,
        )
        var tapPulseMs = 75

        @Switch(
            title = "Debug: Predicted Landing Box",
            description = "While NoJumpDelay is on and jump is held, outlines where you're predicted to land. " +
                "Magenta normally, yellow if the jump after that landing is 3 ticks or shorter.",
        )
        var debugLandingBox = false
    }

    @Accordion(title = "FastPlace", subcategory = "Features", collapsed = true)
    object FastPlace {
        @Primary
        @Switch(
            title = "FastPlace",
            description = "Removes the 4-tick right-click delay while right-click is held, so a block is placed every tick.",
        )
        var enabled = false

        @Keybind(title = "Toggle Key", description = "Turns FastPlace on or off.")
        var toggleKey: OneConfigKeybind = KeybindHelper.builder().key(Platform.compatibility().keys().keyQ).build()

        @Slider(
            title = "CPS",
            description = "Right-click CPS EvergreenHUD shows while FastPlace is placing. See CPS Margin for the flicker.",
            min = 1F, max = 100F, step = 1F,
        )
        var cps = 25

        @Slider(
            title = "CPS Margin",
            description = "How far each tick's simulated clicks may land above or below CPS.",
            min = 10F, max = 30F, step = 1F,
        )
        var cpsMargin = 20
    }

    @Accordion(title = "OnlyPlace", subcategory = "Features", collapsed = true)
    object OnlyPlace {
        @Primary
        @Switch(
            title = "OnlyPlace",
            description = "Blocks can only be placed into the spots listed below. Every other right-click works as normal.",
        )
        var enabled = false

        @Keybind(title = "Toggle Key", description = "Turns OnlyPlace on or off. No key by default.")
        var toggleKey: OneConfigKeybind = KeybindHelper.builder().build()

        @Keybind(
            title = "Edit Key",
            description = "Turns edit mode on or off. In edit mode, left-click a block to add or remove a spot.",
        )
        var editKey: OneConfigKeybind = KeybindHelper.builder().key(Platform.compatibility().keys().keyK).build()

        @Dropdown(
            title = "Edit Click Adds",
            description = "What a left-click in edit mode adds or removes. \"Where a block would go\" is the " +
                "block in front of the face you click (or the block itself if it can be replaced, like tall grass).",
            options = ["Where a block would go", "The block you hit"],
        )
        var editTarget = 0

        @Switch(
            title = "Show Highlights While Not Editing",
            description = "Keep the red spot boxes visible while OnlyPlace is on. Edit mode always shows them.",
        )
        var showHighlights = false

        @Switch(
            title = "Predict Spots As Placed",
            description = "NoJumpDelay's jump prediction treats every empty spot on the list as a normal full block, " +
                "as if you'd already placed it. Spots that already hold a block use that block. Works even " +
                "while OnlyPlace is off.",
        )
        var predictSpotsPlaced = false

        @Slider(
            title = "New Spot Press Length (ms)",
            description = "Press length a new spot starts with: how long the right-click key lights up on the " +
                "keystrokes display when a block lands there (OnlyPlace without FastPlace).",
            min = 0F, max = 2000F, step = 5F,
        )
        var newSpotPressMs = 50
    }

    @Accordion(title = "Modern Ice", subcategory = "Features", collapsed = true)
    object ModernIce {
        @Primary
        @Switch(
            title = "Modern Ice",
            description = "Ice and packed ice keep their slipperiness at block edges and corners, like in 1.20 and " +
                "newer: friction comes from the block you're actually standing on, not the one under your centre.",
        )
        var enabled = false
    }

    // The @Keybind fields above only store which key is chosen. The keybinds that actually toggle
    // are separate ones registered from them (same pattern as PolySprint), re-registered whenever
    // the chosen key changes. BindNotInScreen: they don't fire while a menu or chat is open.
    @Transient
    private var registeredNjdKey: OneConfigKeybind? = null

    @Transient
    private var registeredFastPlaceKey: OneConfigKeybind? = null

    @Transient
    private var registeredOnlyPlaceKey: OneConfigKeybind? = null

    @Transient
    private var registeredEditKey: OneConfigKeybind? = null

    init {
        addCallback("OnlyPlace.editKey") { registerEditKey() }
        hideIf("compatibilityWarning") { EvergreenCompat.warning() == null }
        addCallback("NoJumpDelay.toggleKey") { registerNjdKey() }
        addCallback("FastPlace.toggleKey") { registerFastPlaceKey() }
        addCallback("OnlyPlace.toggleKey") { registerOnlyPlaceKey() }
    }

    override fun initialize(isProfileSwitch: Boolean) {
        super.initialize(isProfileSwitch)
        val text = EvergreenCompat.warning()
        if (text == null) {
            // Compatible: take the warning off the card entirely, so no empty "Compatibility" section shows.
            tree?.remove("compatibilityWarning")
        } else {
            getProperty("compatibilityWarning")?.let { warning ->
                warning.addMetadata("type", "warning")
                warning.addMetadata("description", text)
            }
        }
        addSpotList()
        registerNjdKey()
        registerFastPlaceKey()
        registerOnlyPlaceKey()
        registerEditKey()
    }

    /**
     * The OnlyPlace spot list: one full-width row at the bottom of the OnlyPlace dropdown, drawn by
     * our own visualizer. Not a saved option (spots live in their own file, see OnlyPlaceSpots).
     */
    private fun addSpotList() {
        val onlyPlace = tree?.getChild("OnlyPlace") ?: return
        if (onlyPlace.get("spots") != null) return
        val list = Properties.dummy("spots", "Spots", null)
        list.addMetadata("visualizer", SpotListVisualizer)
        list.addMetadata("fullWidth", true)
        list.addMetadata("hideLabel", true)
        onlyPlace.put(list)
    }

    private fun registerNjdKey() {
        registeredNjdKey = register(registeredNjdKey, NoJumpDelay.toggleKey, "NoJumpDelay.enabled")
    }

    private fun registerFastPlaceKey() {
        registeredFastPlaceKey = register(registeredFastPlaceKey, FastPlace.toggleKey, "FastPlace.enabled")
    }

    private fun registerOnlyPlaceKey() {
        registeredOnlyPlaceKey = register(registeredOnlyPlaceKey, OnlyPlace.toggleKey, "OnlyPlace.enabled")
    }

    private fun registerEditKey() {
        registeredEditKey = register(registeredEditKey, OnlyPlace.editKey) { OnlyPlaceEdit.toggle() }
    }

    private fun register(previous: OneConfigKeybind?, chosen: OneConfigKeybind, switchPath: String): OneConfigKeybind? =
        register(previous, chosen) { toggle(switchPath) }

    private fun register(previous: OneConfigKeybind?, chosen: OneConfigKeybind, onPress: () -> Unit): OneConfigKeybind? {
        previous?.let { KeybindManager.unregister(it) }
        if (!chosen.isBound) return null
        val bind = BindNotInScreen(chosen.keyCodes, chosen.mouseBtns, chosen.mods, chosen.durationNanos) { pressed ->
            if (pressed) onPress()
            true
        }
        return KeybindManager.register(bind)
    }

    /** Flips a switch through its config property, so the WeTweaks card updates and the change is saved. */
    private fun toggle(switchPath: String) {
        val prop = getProperty(switchPath) ?: return
        prop.setAs(!(prop.getAs<Boolean>()))
        save()
    }
}
