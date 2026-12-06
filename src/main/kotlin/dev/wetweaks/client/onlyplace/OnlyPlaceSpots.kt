package dev.wetweaks.client.onlyplace

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import com.google.gson.GsonBuilder
import com.google.gson.reflect.TypeToken
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.client.Minecraft
import org.slf4j.LoggerFactory
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import kotlin.math.floor

/** One whitelisted spot. Plain fields so Gson can read and write it. */
class Spot(
    var name: String = "",
    var x: Int = 0,
    var y: Int = 0,
    var z: Int = 0,
    /** 0 overworld, -1 nether, 1 end. */
    var dimension: Int = 0,
    var pressMs: Int = 50,
) {
    fun at(bx: Int, by: Int, bz: Int, dim: Int) = x == bx && y == by && z == bz && dimension == dim
}

/**
 * OnlyPlace's spots, grouped per world: a singleplayer save folder (`singleplayer:<folder>`) or a
 * server address (`server:<address>`). Saved to `config/wetweaks-onlyplace.json`, separate from the
 * OneConfig card, because it's world data rather than settings.
 *
 * Only touched from the client thread (game ticks, rendering and the OneConfig screen all run there).
 */
object OnlyPlaceSpots {
    private val LOGGER = LoggerFactory.getLogger("WeTweaks")
    private val GSON = GsonBuilder().setPrettyPrinting().create()
    private val TYPE = object : TypeToken<LinkedHashMap<String, MutableList<Spot>>>() {}.type
    private const val FILE = "wetweaks-onlyplace.json"

    const val MIN_PRESS_MS = 0
    const val MAX_PRESS_MS = 2000

    private var worlds = LinkedHashMap<String, MutableList<Spot>>()

    /** Bumped on every change so the settings list redraws. */
    var revision by mutableIntStateOf(0)
        private set

    private val path get() = FabricLoader.getInstance().configDir.resolve(FILE)

    fun load() {
        try {
            val p = path
            if (!Files.exists(p)) return
            val loaded: LinkedHashMap<String, MutableList<Spot>>? =
                GSON.fromJson(String(Files.readAllBytes(p), StandardCharsets.UTF_8), TYPE)
            worlds = LinkedHashMap()
            loaded?.forEach { (world, spots) ->
                val clean = spots.filterNotNull().onEach {
                    if (it.name == null) it.name = ""
                    it.pressMs = it.pressMs.coerceIn(MIN_PRESS_MS, MAX_PRESS_MS)
                }
                if (clean.isNotEmpty()) worlds[world] = clean.toMutableList()
            }
        } catch (e: Exception) {
            LOGGER.error("Couldn't read {}", FILE, e)
        }
        revision++
    }

    private fun save() {
        try {
            Files.write(path, GSON.toJson(worlds, TYPE).toByteArray(StandardCharsets.UTF_8))
        } catch (e: Exception) {
            LOGGER.error("Couldn't save {}", FILE, e)
        }
    }

    /** Call after changing a spot's fields in place. */
    fun changed() {
        revision++
        save()
    }

    /** Which world the player is in, or null outside a world. */
    fun currentWorld(): String? {
        val mc = Minecraft.getInstance()
        if (mc.world == null) return null
        val server = mc.getServer()
        if (mc.isIntegratedServerRunning() && server != null) {
            return "singleplayer:" + server.getWorldSaveName()
        }
        val entry = mc.getCurrentServerEntry() ?: return null
        return "server:" + normalizeAddress(entry.ip)
    }

    private fun normalizeAddress(ip: String?): String {
        var a = (ip ?: "").trim().lowercase()
        if (a.endsWith(":25565")) a = a.removeSuffix(":25565")
        return a.trimEnd('.')
    }

    /** Spots of the current world (all dimensions), in the order they were added. */
    fun spotsHere(): List<Spot> = currentWorld()?.let { worlds[it]?.toList() } ?: emptyList()

    fun find(world: String, x: Int, y: Int, z: Int, dimension: Int): Spot? =
        worlds[world]?.firstOrNull { it.at(x, y, z, dimension) }

    /** Adds a spot unless one is already there. Returns whether it was added. */
    fun add(world: String, x: Int, y: Int, z: Int, dimension: Int, pressMs: Int): Boolean {
        if (find(world, x, y, z, dimension) != null) return false
        worlds.getOrPut(world) { mutableListOf() }.add(
            Spot("", x, y, z, dimension, pressMs.coerceIn(MIN_PRESS_MS, MAX_PRESS_MS))
        )
        changed()
        return true
    }

    fun remove(world: String, spot: Spot) {
        val list = worlds[world] ?: return
        list.removeIf { it === spot }
        if (list.isEmpty()) worlds.remove(world)
        changed()
    }

    /**
     * Adds a spot at the block the player is standing on (just under the feet, so a slab or snow
     * layer counts as itself). Returns whether one was added.
     */
    fun addAtPlayer(pressMs: Int): Boolean {
        val world = currentWorld() ?: return false
        val player = Minecraft.getInstance().player ?: return false
        return add(
            world,
            floor(player.x).toInt(), floor(player.y - 0.001).toInt(), floor(player.z).toInt(),
            player.dimension, pressMs,
        )
    }
}
