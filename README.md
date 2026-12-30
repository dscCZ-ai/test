# Calculator

Fabric client mod for Minecraft **26.4**. Press **C** in-game to open an interactive calculator.

## Features

- Key binding **C** (rebindable in Options → Controls) opens the calculator menu
- Buttons and typing for plus, minus, times / multiplied by, divided by, power / to the power of, and square root
- Mixed expressions with parentheses and the usual order of operations
- Chained powers associate right to left (`2^3^2` = `512`)
- Division by zero shows `This calculation is undefined.`
- Square root of a negative number shows `There is no real result.`
- A valid numeric result is copied to the system clipboard automatically, ready to paste into chat, signs, or elsewhere
- Invalid-case messages are not copied
- The menu is laid out in Minecraft GUI coordinates, so **GUI Scale** changes its on-screen size
- Display settings on the left of the menu: brightness, saturation, visibility, contrast, opacity, hue, and light/dark theme. Visibility changes how much of the calculator GUI is shown. These settings are saved and restored after the menu closes and after the game restarts
- The menu background is clear, so the world or panorama stays visible behind the calculator
- A customizable sign solver on the right: two teaching lines with three symbols, plus or minus, and a value, then a third line that finds the missing symbol. Line 3 has no value box. The value fields and calculated result button are white with dark text so the written values stay easy to read. Signs stay in this panel and are not on the main calculator keypad
- The calculator delete icon is drawn 2.5 times larger than the other keypad labels

## Requirements

- Minecraft 26.4
- Fabric Loader 0.20.1 or newer
- Fabric API for 26.4
- Java 25

Minecraft 26.4.1 is a later hotfix. This mod targets 26.4 (`minecraft` `~26.4` in `fabric.mod.json`).

## Install

1. Install [Fabric Loader](https://fabricmc.net/use/installer/) for Minecraft 26.4.
2. Put [Fabric API](https://modrinth.com/mod/fabric-api) for 26.4 in the `mods` folder.
3. Build this project (`./gradlew build`) or use the produced jar.
4. Copy `build/libs/calculator-26.4.jar` into `.minecraft/mods`.
5. Launch the Fabric 26.4 profile, join a world, and press **C**.

Change the menu size with Options → Video Settings → GUI Scale.

After a valid calculation, the result is already on the clipboard. Open chat or a sign and paste with **Ctrl+V**.

## Build

```bash
./gradlew build
```

The playable jar is `build/libs/calculator-26.4.jar`. Ignore `calculator-26.4-sources.jar`.

## Math rules

Order of operations:

1. Parentheses
2. Square root, and power / to the power of
3. Times / multiplied by, and divided by, left to right
4. Plus and minus, left to right

Accepted wording includes `plus`, `minus`, `times`, `multiplied by`, `divided by`, `power`, `to the power of`, and `square root`, plus the symbols `+ - * × / ÷ ^ ** √`.

## Sign symbols

The screenshot in the task shows three identical lightning bolts, three identical rainbow arcs, and one eight-point star:

1. `⚡ + ⚡ + ⚡ = 45`
2. `🌈 + 🌈 + 🌈 = 31`
3. `⚡ + 🌈 + ★ = 74`

`31` is not divisible by `3`, so the three identical rainbows cannot each have the same integer value if `+` means addition. Pixel counts and arc counts have the same problem: identical glyphs would still triple to a multiple of 3.

The unique real values that reproduce all three lines are:

| Glyph | Value |
| --- | --- |
| Lightning `⚡` | `15` |
| Rainbow arc `🌈` | `31/3` |
| Eight-point star `★` | `146/3` |

Check:

- `15 + 15 + 15 = 45`
- `31/3 + 31/3 + 31/3 = 31`
- `15 + 31/3 + 146/3 = 74`

Those values belong to the right-hand Signs panel. The main calculator keypad does not enter sign glyphs.

A second sign shows sun/gear, cross, and crescent moon, with no totals:

1. sun/gear + sun/gear + sun/gear
2. cross + cross + cross
3. sun/gear + cross + crescent moon

Those three glyphs are available in the right-hand Signs slots. Because that screen shows no values, the calculator does not invent totals for them. Enter the first two line values in the Signs panel. Line 3 then calculates a `?` from the learned symbols and does not take a typed value.
