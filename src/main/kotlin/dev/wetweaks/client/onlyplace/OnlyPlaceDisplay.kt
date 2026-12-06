package dev.wetweaks.client.onlyplace

import dev.wetweaks.client.WeTweaksConfig
import net.minecraft.client.Minecraft
import org.polyfrost.oneconfig.api.event.v1.eventHandler
import org.polyfrost.oneconfig.api.event.v1.events.TickEvent

/**
 * What EvergreenHUD's RMB key and right-click CPS show while OnlyPlace is on.
 *
 * - OnlyPlace is what's stopping a real placement ([blocking]): RMB dark and nothing counted,
 *   with or without FastPlace (FastPlaceCps stops its simulated clicks too).
 * - FastPlace on otherwise: FastPlace's own strobe and simulated CPS (FastPlaceCps).
 * - OnlyPlace alone, a right-click that would really place a block ([OnlyPlaceGate.placementContext]):
 *   each placement into a listed spot lights RMB for 25 ms dark, then the spot's own press length;
 *   CPS counts placements. Both edges are measured from the placement, and a new one replaces the
 *   window showing.
 * - OnlyPlace alone, a placeable aimed at air ([atAir]): RMB dark, nothing counted.
 * - Anything else (a placement vanilla refuses, eating, chests, doors): EvergreenHUD's real button
 *   and count.
 *
 * Context and blocking are judged once per tick (end of tick, after this tick's right-click ran).
 */
object OnlyPlaceDisplay {
    private const val GAP_NS = 25_000_000L
    private const val WINDOW_NS = 1_000_000_000L

    /** Times (System.nanoTime) of real placements; same unit and window EvergreenHUD uses. */
    private val placements = ArrayList<Long>(64)
    private var windowStart = 0L
    private var windowEnd = 0L

    /** A placeable is aimed at a block face, so OnlyPlace decides what right-click does. */
    @JvmStatic
    var context = false
        private set

    /** OnlyPlace is the reason a placement isn't happening right now. */
    @JvmStatic
    var blocking = false
        private set

    /** A placeable in hand aimed at nothing. */
    private var atAir = false

    fun initialize() {
        eventHandler { _: TickEvent.End -> tick() }
    }

    private fun tick() {
        val mc = Minecraft.getInstance()
        if (!WeTweaksConfig.OnlyPlace.enabled || mc.player == null) {
            context = false
            blocking = false
            atAir = false
            placements.clear()
            windowEnd = 0L
            return
        }
        context = OnlyPlaceGate.placementContext()
        atAir = OnlyPlaceGate.placeableAtAir()
        blocking = context && mc.screen == null && mc.options.keyUse.isDown && OnlyPlaceGate.aimedPlacementBlocked()
    }

    /** A block was just placed into a listed spot whose press length is [pressMs]. */
    @JvmStatic
    fun onPlaced(pressMs: Int) {
        val now = System.nanoTime()
        windowStart = now + GAP_NS
        windowEnd = windowStart + pressMs.coerceAtLeast(0) * 1_000_000L
        placements.add(now)
    }

    /** RMB drawn pressed (true), released (false), or null to leave EvergreenHUD's real button. */
    @JvmStatic
    fun rmbOverride(): Boolean? {
        if (!WeTweaksConfig.OnlyPlace.enabled) return null
        if (blocking) return false
        if (WeTweaksConfig.FastPlace.enabled) return null
        if (atAir) return false
        if (!context) return null
        val now = System.nanoTime()
        return now >= windowStart && now < windowEnd
    }

    /** Right-click clicks to count instead of the real ones, or null for EvergreenHUD's own. */
    @JvmStatic
    fun clicksOverride(): ArrayList<Long>? {
        if (!WeTweaksConfig.OnlyPlace.enabled || WeTweaksConfig.FastPlace.enabled) return null
        val now = System.nanoTime()
        placements.removeIf { now - it > WINDOW_NS }
        return if (context || atAir || placements.isNotEmpty()) placements else null
    }
}
