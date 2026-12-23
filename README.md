# HudRendererLib

HudRendererLib is a client-side Fabric and NeoForge mod for Minecraft 26.3 that renders configurable heads-up display (HUD) elements for other mods, using Cloth Config's AutoConfig.

## Features

- Text-only and custom HUD elements, with configurable positions and anchors
- A HUD Element Editor for selecting and dragging elements registered by other mods
- Shared padding, text colour, text shadows, width, backdrop, number spacing and text alignment settings, with per-element overrides
- Vanilla HUD layer anchors on both loaders
- Elements move out of the way of the game's status effects, boss bars and scoreboard while those are showing
- Elements on a vanilla layer hide with F1 and draw only when the game draws that layer (e.g. `HEALTH_BAR` only in survival and adventure mode), except `SLEEP`, which always draws, and `SUBTITLES`, which draws under F1 while an in-game screen is open

## Requirements

- Minecraft 26.3
- Java 25+
- [Fabric Loader](https://fabricmc.net/use/) 0.19.5+ with [Fabric API](https://modrinth.com/mod/fabric-api) ([download the latest release](https://modrinth.com/mod/fabric-api/versions)), or [NeoForge](https://neoforged.net/) 26.3.0.99+
- [Cloth Config](https://modrinth.com/mod/cloth-config) 26.3.159+ ([download the latest release](https://modrinth.com/mod/cloth-config/versions))
- [Mod Menu](https://modrinth.com/mod/modmenu) (optional on Fabric, adds a config button in the mods list) ([download the latest release](https://modrinth.com/mod/modmenu/versions))

## Commands/Keybinds

- `/hudelementeditor`, `Numpad Plus` - opens the HUD Element Editor
- `/hudrendererlibconfig`, `Numpad Enter` - opens the HudRendererLib Config Editor
- In the element editor: click to select, drag to move, arrow keys for precise movement, `Ctrl` for x5, `Shift` for x10, and `Space` to cycle the anchor
- `Save & Close` saves positions, `Undo & Close` or `Escape` closes without saving

## Config

The config editor controls the screen margin, element padding, maximum text width, text shadows, text colour and backdrop opacity.

Number Spacing keeps an element as wide as its longest numbers need, with empty space or with leading zeros. Text Alignment puts the name and the value of each line at both edges of the element, or together on one side. Automatic is both edges for lists of names and values, and otherwise the side of the screen that the element is anchored to. Both can also be set for one element.

Show Vanilla Status Effects controls the game's status effect icons. Avoid Vanilla HUD moves elements that touch the game's own HUD: to the left of the scoreboard, and below status effects, boss bars and the demo's remaining time.

A mod that draws its own status effect display can hide the vanilla icons only while that display is on.

## Documentation

- [Building and GameTests](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/GRADLE_RUN_TASKS.md)
- [Releases](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/RELEASE.md)
- [Modrinth publishing](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/MODRINTH.md)
- [CurseForge publishing](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/CURSEFORGE.md)
- [API](docs/API.md) - dependency setup, config registration, text and custom elements, bounds for the editor, layer anchors and status effect integration
- [Development](docs/DEVELOPMENT.md) - client test suites and the release workflow
- [Maven Central publishing](docs/PUBLISHING.md) - Central credentials, signing key and release
