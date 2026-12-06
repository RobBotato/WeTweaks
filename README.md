# WeTweaks

An addon for [EvergreenHUD](https://github.com/Polyfrost/EvergreenHUD) on Minecraft 1.8.9 (Fabric/Ornithe). It adds NoJumpDelay, FastPlace, OnlyPlace and Modern Ice, and makes EvergreenHUD's Keystrokes display them like real key presses.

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

### OnlyPlace
Lets you place blocks only into spots you picked. Every other right-click (eating, opening chests and doors, bows, pearls) works as normal.

- **Spots are saved per world.** Each singleplayer world and each server has its own list, split by dimension.
- **Adding spots.** Press the edit key (K) to enter edit mode, then left-click blocks to add or remove a spot. Breaking is paused while you edit, and right-click still works. You can also add the block you're standing on from the spot list on the WeTweaks card.
- **Highlights.** Spots show as red boxes, visible through walls. They always show in edit mode, and outside it only if you turn that on.
- **Placing.** Holding right-click places every tick on a listed spot, even without FastPlace. Anywhere else nothing is placed.
- **Keystrokes and CPS.** When OnlyPlace stops a placement, the RMB key stays dark and nothing is counted. Without FastPlace, each placement lights the RMB key for that spot's press length and counts as one click. Right-clicks that wouldn't place a block show as normal.

**Predict Spots As Placed** (optional) makes NoJumpDelay's jump prediction treat empty spots as full blocks, as if you'd already placed them. This works even while OnlyPlace is off.

### Modern Ice
Ice and packed ice stay slippery at block edges and corners, like in 1.20 and newer. Friction comes from the block you're actually standing on, not the one under your centre. Slime and other blocks keep their 1.8 behaviour. NoJumpDelay's prediction uses the same rule.

## Requirements

- Minecraft 1.8.9 with Ornithe (Fabric Loader 0.19.3 or newer), running on Java 25. OneClient's 1.8.9 Fabric instance works.
- EvergreenHUD (see [Compatibility](#compatibility) for supported versions)
- OneConfig 1.9.5 or newer
- PolyCompose 3.0.9 or newer
- Fabric Language Kotlin 1.14.2 or newer

## Install

Put the WeTweaks jar in your mods folder, next to EvergreenHUD. Settings are in OneConfig (Right Shift) under **WeTweaks**.

## Settings

Each feature has its own dropdown, with its on/off switch in the header.

**NoJumpDelay**

| Setting | Default | |
|---|---|---|
| NoJumpDelay | Off | |
| Toggle Key | B | |
| Tap Pulse Duration | 75 ms | Length of each tap in tapped mode |
| Debug: Predicted Landing Box | Off | Outlines your predicted landing. Magenta normally, yellow when tapped mode is next |

**FastPlace**

| Setting | Default | |
|---|---|---|
| FastPlace | Off | |
| Toggle Key | Q | Q is also vanilla's Drop Item key |
| CPS | 25 | Right-click CPS shown while placing |
| CPS Margin | 20 | How much the CPS flickers |

**OnlyPlace**

| Setting | Default | |
|---|---|---|
| OnlyPlace | Off | |
| Toggle Key | None | |
| Edit Key | K | Turns edit mode on or off |
| Edit Click Adds | Where a block would go | Or "The block you hit" |
| Show Highlights While Not Editing | Off | Shows spot boxes while OnlyPlace is on |
| Predict Spots As Placed | Off | See [OnlyPlace](#onlyplace) |
| New Spot Press Length | 50 ms | How long the RMB key lights up per placement on a new spot. Each spot's length can be changed in the list |
| Spots | | The list for the world you're in: name, position, press length, delete |

**Modern Ice**

| Setting | Default | |
|---|---|---|
| Modern Ice | Off | |

Toggle keys don't fire while chat or a menu is open.

For crisper spacebar and RMB flicker, lower Keystrokes' background fade times.

Updating from 1.0.0: settings were reorganised, so your WeTweaks switches, keys and sliders reset to their defaults once.

## Servers

NoJumpDelay, FastPlace, OnlyPlace and Modern Ice change how the game plays. Many servers don't allow them, Hypixel included. Check a server's rules before using them there.

## Compatibility

WeTweaks hooks into EvergreenHUD's internals, so each WeTweaks version supports specific EvergreenHUD versions.

| WeTweaks | EvergreenHUD |
|---|---|
| 2.0.0 | 3.10.x |
| 1.0.0 | 3.10.x |

If your EvergreenHUD isn't supported, the game still starts. NoJumpDelay, FastPlace, OnlyPlace and Modern Ice keep working, but the Keystrokes and CPS changes turn off, and the WeTweaks card shows a warning with both versions. Update WeTweaks once a version supporting your EvergreenHUD is out.

## Building

Needs JDK 25.

1. Copy `evergreenhud-3.10.1+1.8.9.jar` into `libs/`. EvergreenHUD isn't published to a Maven repository for 1.8.9, so the build compiles against this jar. It isn't packaged into WeTweaks.
2. Run `./gradlew build`.

The jar is written to `build/libs/`.

## License

[MIT](LICENSE)
