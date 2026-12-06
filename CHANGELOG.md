# Changelog

## 2.0.0

For EvergreenHUD 3.10.x on Minecraft 1.8.9.

- OnlyPlace: blocks can only be placed into spots you picked. Other right-clicks work as normal.
  - Spot list per world and server, split by dimension, on the WeTweaks card. Each spot has a name and its own press length.
  - Edit mode (key K): left-click blocks to add or remove spots. Choose whether a click adds where a block would go or the block you hit.
  - Red spot highlights, through walls. Optional outside edit mode.
  - Holding right-click places every tick on listed spots, even without FastPlace.
  - Keystrokes and CPS: blocked placements show a dark RMB key and count nothing. Without FastPlace, each placement lights the RMB key for the spot's press length and counts as one click.
  - Optional toggle key (unbound by default).
  - Predict Spots As Placed: NoJumpDelay's prediction treats empty spots as full blocks. Works even with OnlyPlace off.
- Modern Ice: ice and packed ice stay slippery at block edges and corners, like 1.20+. Off by default. NoJumpDelay's prediction follows it.
- FastPlace: the RMB key and CPS stay dark while OnlyPlace is stopping a placement.
- Settings: each feature is now a dropdown with its switch in the header. The landing box debug option moved into NoJumpDelay.
- Settings from 1.0.0 reset to defaults once, because of the new layout.

## 1.0.0

First release, for EvergreenHUD 3.10.x on Minecraft 1.8.9.

- NoJumpDelay, with a toggle key (B).
- Predictive spacebar for NoJumpDelay: held mode with mid-air repress, tapped mode for headhits and slab boosts.
- FastPlace, with a toggle key (Q).
- FastPlace CPS display with adjustable value and flicker, plus RMB flicker.
- Debug: predicted landing box.
- Mod icon, shown on the OneConfig card and in mod lists.
