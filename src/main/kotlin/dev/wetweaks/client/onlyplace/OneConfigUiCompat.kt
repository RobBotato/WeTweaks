package dev.wetweaks.client.onlyplace

import org.slf4j.LoggerFactory

/**
 * Checks that the OneConfig UI controls the spot list uses still exist exactly as WeTweaks was
 * compiled against. They're marked experimental, so a OneConfig update may change them, and
 * calling a changed one would crash the settings screen. If any is missing, the list shows a
 * notice instead; OnlyPlace itself is unaffected.
 *
 * Each entry is the control's compiled method (as `SpotListVisualizer` calls it): facade class,
 * exact JVM name (Kotlin adds a hash suffix for inline-class parameters), parameter count and
 * first parameter type. After a OneConfig update, compare with
 * `javap -c -p build/classes/kotlin/main/dev/wetweaks/client/onlyplace/SpotListVisualizer.class`.
 */
object OneConfigUiCompat {
    private val LOGGER = LoggerFactory.getLogger("WeTweaks")
    private const val PKG = "org.polyfrost.oneconfig.api.ui.v1.components."

    private class Required(val cls: String, val method: String, val params: Int, val first: Class<*>)

    private val REQUIRED = listOf(
        Required("TextKt", "Text-b9f8BRs", 15, String::class.java),
        Required("TextFieldKt", "TextField-Tu70ims", 26, String::class.java),
        Required("NumberFieldKt", "NumberField-XC0XZ40", 29, Float::class.javaPrimitiveType!!),
        Required("TextButtonKt", "TextButton-ReN1IOk", 23, String::class.java),
        Required("IconButtonKt", "IconButton-Jcdl_xw", 27, String::class.java),
    )

    val available: Boolean by lazy {
        val missing = REQUIRED.filterNot(::has)
        if (missing.isNotEmpty()) {
            LOGGER.warn(
                "OnlyPlace spot list hidden: OneConfig UI controls changed ({})",
                missing.joinToString { it.method },
            )
        }
        missing.isEmpty()
    }

    private fun has(r: Required): Boolean = try {
        Class.forName(PKG + r.cls).methods.any {
            it.name == r.method && it.parameterCount == r.params && it.parameterTypes[0] == r.first
        }
    } catch (e: Throwable) {
        false
    }
}
