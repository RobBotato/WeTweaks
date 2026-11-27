package dev.wetweaks.client

import org.polyfrost.oneconfig.api.config.v1.Config
import org.polyfrost.oneconfig.api.config.v1.annotations.Info
import org.polyfrost.oneconfig.api.config.v1.annotations.Keybind
import org.polyfrost.oneconfig.api.config.v1.annotations.Slider
import org.polyfrost.oneconfig.api.config.v1.annotations.Switch
import org.polyfrost.oneconfig.api.ui.v1.keybind.BindNotInScreen
import org.polyfrost.oneconfig.api.ui.v1.keybind.KeybindHelper
import org.polyfrost.oneconfig.api.ui.v1.keybind.KeybindManager
import org.polyfrost.oneconfig.api.ui.v1.keybind.OneConfigKeybind
import org.polyfrost.oneconfig.api.platform.v1.Platform

/** WeTweaks's own OneConfig card. Mixins read these values directly. */
object WeTweaksConfig : Config("wetweaks.json", "assets/wetweaks/icon.png", "WeTweaks", Category.QOL) {

    // Shown at the top of the card only when the installed EvergreenHUD isn't supported by this
    // WeTweaks (see EvergreenCompat). Its text is filled in at runtime with the actual versions.
    @Info(
        title = "EvergreenHUD version not supported",
        icon = "assets/oneconfig/ico/warning.svg",
        subcategory = "Compatibility",
    )
    var compatibilityWarning = false

    @Switch(
        title = "NoJumpDelay",
        description = "Removes the 10-tick jump delay while jump is held, so you jump again as soon as you land.",
        subcategory = "NoJumpDelay",
    )
    var noJumpDelay = false

    @Keybind(title = "NoJumpDelay Toggle Key", description = "Turns NoJumpDelay on or off.", subcategory = "NoJumpDelay")
    var noJumpDelayKey: OneConfigKeybind = KeybindHelper.builder().key(Platform.compatibility().keys().keyB).build()

    @Slider(
        title = "Tap Pulse Duration (ms)",
        description = "With NoJumpDelay on, how long the spacebar flashes per jump in tapped mode (headhits, slab boosts).",
        min = 0F, max = 100F, step = 1F,
        subcategory = "NoJumpDelay",
    )
    var tapPulseMs = 75

    @Switch(
        title = "FastPlace",
        description = "Removes the 4-tick right-click delay while right-click is held, so a block is placed every tick.",
        subcategory = "FastPlace",
    )
    var fastPlace = false

    @Keybind(title = "FastPlace Toggle Key", description = "Turns FastPlace on or off.", subcategory = "FastPlace")
    var fastPlaceKey: OneConfigKeybind = KeybindHelper.builder().key(Platform.compatibility().keys().keyQ).build()

    @Slider(
        title = "FastPlace CPS",
        description = "Right-click CPS EvergreenHUD shows while FastPlace is placing. See FastPlace CPS Margin for the flicker.",
        min = 1F, max = 100F, step = 1F,
        subcategory = "FastPlace",
    )
    var fastPlaceCps = 25

    @Slider(
        title = "FastPlace CPS Margin",
        description = "How far each tick's simulated clicks may land above or below FastPlace CPS (AutoKeystrokes used 2).",
        min = 10F, max = 30F, step = 1F,
        subcategory = "FastPlace",
    )
    var fastPlaceCpsMargin = 20

    @Switch(
        title = "Debug: Predicted Landing Box",
        description = "While NoJumpDelay is on and jump is held, outlines where you're predicted to land. " +
            "Magenta normally, yellow if the jump after that landing is 3 ticks or shorter.",
        subcategory = "Debug",
    )
    var debugLandingBox = false

    // The @Keybind fields above only store which key is chosen. The keybinds that actually toggle
    // are separate ones registered from them (same pattern as PolySprint), re-registered whenever
    // the chosen key changes. BindNotInScreen: they don't fire while a menu or chat is open.
    @Transient
    private var registeredNjdKey: OneConfigKeybind? = null

    @Transient
    private var registeredFastPlaceKey: OneConfigKeybind? = null

    init {
        hideIf("compatibilityWarning") { EvergreenCompat.warning() == null }
        addCallback("noJumpDelayKey") { registeredNjdKey = register(registeredNjdKey, noJumpDelayKey, "noJumpDelay") }
        addCallback("fastPlaceKey") { registeredFastPlaceKey = register(registeredFastPlaceKey, fastPlaceKey, "fastPlace") }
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
        registeredNjdKey = register(registeredNjdKey, noJumpDelayKey, "noJumpDelay")
        registeredFastPlaceKey = register(registeredFastPlaceKey, fastPlaceKey, "fastPlace")
    }

    private fun register(previous: OneConfigKeybind?, chosen: OneConfigKeybind, switchId: String): OneConfigKeybind? {
        previous?.let { KeybindManager.unregister(it) }
        if (!chosen.isBound) return null
        val bind = BindNotInScreen(chosen.keyCodes, chosen.mouseBtns, chosen.mods, chosen.durationNanos) { pressed ->
            if (pressed) toggle(switchId)
            true
        }
        return KeybindManager.register(bind)
    }

    /** Flips a switch through its config property, so the WeTweaks card updates and the change is saved. */
    private fun toggle(switchId: String) {
        val prop = getProperty(switchId) ?: return
        prop.setAs(!(prop.getAs<Boolean>()))
        save()
    }
}
