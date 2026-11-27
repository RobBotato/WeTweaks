# WeTweaks

An addon for [EvergreenHUD](https://github.com/Polyfrost/EvergreenHUD) on Minecraft 1.8.9 (Fabric/Ornithe). It adds NoJumpDelay and FastPlace, and makes EvergreenHUD's Keystrokes display them like real key presses.

WeTweaks doesn't replace or bundle EvergreenHUD. It hooks into the copy you already have installed.

## Features

### NoJumpDelay
Removes vanilla's 10-tick jump cooldown while jump is held, so you jump again the tick you land.

The Keystrokes spacebar shows what your hands would have had to do without it:
- **Held mode.** When vanilla would have forced a repress, the spacebar releases halfway through the jump and presses again at three quarters, before you land. It stays held when no repress is needed.
- **Tapped mode.** In headhits and slab boosts (next jump 3 ticks or less), the spacebar shows one short tap per jump.

WeTweaks predicts where you'll land by running Minecraft 1.8.9's own movement and collision code ahead of time. It assumes your keys and aim stay the same. Walls, ceilings, slabs, stairs, ice, slime and soul sand are all accounted for.

### FastPlace
Removes the 4-tick right-click delay while right-click is held, so you place a block every tick.

While FastPlace is placing:
- The right-click CPS shows a set value with some flicker, instead of counting one click per hold. This works on Keystrokes' Click Counter and on EvergreenHUD's CPS HUD.
- The RMB key flickers once per placement.

## Requirements

- Minecraft 1.8.9 with Ornithe (Fabric Loader 0.19.3 or newer), running on Java 25. OneClient's 1.8.9 Fabric instance works.
- EvergreenHUD (see [Compatibility](#compatibility) for supported versions)
- OneConfig 1.9.5 or newer
- PolyCompose 3.0.9 or newer
- Fabric Language Kotlin 1.14.2 or newer

## Install

Put the WeTweaks jar in your mods folder, next to EvergreenHUD. Settings are in OneConfig (Right Shift) under **WeTweaks**.

## Settings

| Setting | Default | |
|---|---|---|
| NoJumpDelay | Off | |
| NoJumpDelay Toggle Key | B | |
| Tap Pulse Duration | 75 ms | Length of each tap in tapped mode |
| FastPlace | Off | |
| FastPlace Toggle Key | Q | Q is also vanilla's Drop Item key |
| FastPlace CPS | 25 | Right-click CPS shown while placing |
| FastPlace CPS Margin | 20 | How much the CPS flickers |
| Debug: Predicted Landing Box | Off | Outlines your predicted landing. Magenta normally, yellow when tapped mode is next |

Toggle keys don't fire while chat or a menu is open.

For crisper spacebar and RMB flicker, lower Keystrokes' background fade times.

## Servers

NoJumpDelay and FastPlace change how the game plays. Many servers don't allow them, Hypixel included. Check a server's rules before using them there.

## Compatibility

WeTweaks hooks into EvergreenHUD's internals, so each WeTweaks version supports specific EvergreenHUD versions.

| WeTweaks | EvergreenHUD |
|---|---|
| 1.0.0 | 3.10.x |

If your EvergreenHUD isn't supported, the game still starts. NoJumpDelay and FastPlace keep working, but the Keystrokes and CPS changes turn off, and the WeTweaks card shows a warning with both versions. Update WeTweaks once a version supporting your EvergreenHUD is out.

## Building

Needs JDK 25.

1. Copy `evergreenhud-3.10.1+1.8.9.jar` into `libs/`. EvergreenHUD isn't published to a Maven repository for 1.8.9, so the build compiles against this jar. It isn't packaged into WeTweaks.
2. Run `./gradlew build`.

The jar is written to `build/libs/`.

## License

[MIT](LICENSE)
