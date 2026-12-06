package dev.wetweaks.client

import dev.wetweaks.client.onlyplace.OnlyPlaceDisplay
import net.minecraft.client.Minecraft
import org.polyfrost.oneconfig.api.event.v1.eventHandler
import org.polyfrost.oneconfig.api.event.v1.events.TickEvent

/**
 * Stand-in right-click CPS while FastPlace runs, ported from AutoKeystrokes.
 *
 * Every client tick that FastPlace is on, right-click is held, no screen is open and no item is
 * being used (eating, drawing a bow: vanilla doesn't repeat then), it adds
 * (target - margin + random * 2 * margin) / 20 clicks (AutoKeystrokes hardcoded margin = 2). The
 * readout is the number of those in the last second, so it hovers around the target with a small
 * flicker and drains over a second after release.
 *
 * It also anchors the RMB key strobe: [beatNanos] is the time of the last tick FastPlace placed on.
 *
 * The EvergreenHUD hooks only call this object; OnlyPlace's display ([OnlyPlaceDisplay]) is
 * consulted first in [activeClicks] and [rmbStrobe].
 */
object FastPlaceCps {
    private const val WINDOW_NS = 1_000_000_000L

    /** Timestamps (System.nanoTime) of simulated clicks; same unit and window EvergreenHUD uses. */
    private val clicks = ArrayList<Long>(128)
    private var accumulator = 0.0

    /** System.nanoTime of the last tick FastPlace was placing on, or 0 when not placing. */
    @JvmStatic
    var beatNanos = 0L
        private set

    fun initialize() {
        eventHandler { _: TickEvent.End -> tick() }
    }

    private fun tick() {
        val mc = Minecraft.getInstance()
        val player = mc.player
        val placing = WeTweaksConfig.FastPlace.enabled && player != null && mc.screen == null &&
            mc.options.keyUse.isDown && !player.hasItemInUse() && !OnlyPlaceDisplay.blocking
        if (!WeTweaksConfig.FastPlace.enabled) {
            clicks.clear()
            accumulator = 0.0
            beatNanos = 0L
            return
        }
        if (!placing) {
            accumulator = 0.0
            beatNanos = 0L
            return
        }
        val now = System.nanoTime()
        beatNanos = now
        val target = WeTweaksConfig.FastPlace.cps.toDouble()
        val margin = WeTweaksConfig.FastPlace.cpsMargin.toDouble()
        accumulator += ((target - margin) + Math.random() * 2.0 * margin) / 20.0
        while (accumulator >= 1.0) {
            clicks.add(now)
            accumulator -= 1.0
        }
    }

    private fun prune() {
        val now = System.nanoTime()
        clicks.removeIf { now - it > WINDOW_NS }
    }

    /**
     * The click list that should replace the real right-click count, else null so EvergreenHUD
     * counts real clicks: OnlyPlace's placements (OnlyPlace without FastPlace), or the simulated
     * clicks (FastPlace on and simulated clicks in the last second). While OnlyPlace is blocking a
     * placement the simulated list is used even when empty, so nothing is counted.
     */
    @JvmStatic
    fun activeClicks(): ArrayList<Long>? {
        OnlyPlaceDisplay.clicksOverride()?.let { return it }
        if (!WeTweaksConfig.FastPlace.enabled) return null
        prune()
        if (OnlyPlaceDisplay.blocking) return clicks
        return if (clicks.isEmpty()) null else clicks
    }

    /**
     * Whether the RMB key should be drawn pressed right now: the first half of each placing tick
     * (25 ms of 50), as AutoKeystrokes' FastPlacePulse does at a 1-tick interval. Null when
     * FastPlace isn't placing, so EvergreenHUD shows the real button.
     */
    @JvmStatic
    fun rmbStrobe(): Boolean? {
        OnlyPlaceDisplay.rmbOverride()?.let { return it }
        val beat = beatNanos
        if (beat == 0L || !WeTweaksConfig.FastPlace.enabled) return null
        val since = System.nanoTime() - beat
        if (since > 100_000_000L) return null // no placing tick for 2 ticks: treat as stopped
        return since < 25_000_000L
    }

    /** Right-click CPS to display: the simulated count while active, else [real]. */
    @JvmStatic
    fun rightCps(real: Int): Int = activeClicks()?.size ?: real
}
