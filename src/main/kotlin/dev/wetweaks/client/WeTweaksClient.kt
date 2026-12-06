package dev.wetweaks.client

import dev.wetweaks.client.onlyplace.OnlyPlaceDisplay
import dev.wetweaks.client.onlyplace.OnlyPlaceSpots
import dev.wetweaks.client.predict.NjdSpacebar
import net.fabricmc.api.ClientModInitializer
import org.polyfrost.oneconfig.api.event.v1.eventHandler
import org.polyfrost.oneconfig.api.event.v1.events.TickEvent
import org.slf4j.LoggerFactory

object WeTweaksClient : ClientModInitializer {
    private val LOGGER = LoggerFactory.getLogger("WeTweaks")

    override fun onInitializeClient() {
        OnlyPlaceSpots.load()
        WeTweaksConfig.preload()
        // OnlyPlaceDisplay first: FastPlaceCps reads its blocking state in the same tick.
        OnlyPlaceDisplay.initialize()
        FastPlaceCps.initialize()
        eventHandler { _: TickEvent.End -> NjdSpacebar.onClientTick() }
        LOGGER.info("WeTweaks loaded")
    }
}
