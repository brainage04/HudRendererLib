# HudRendererLib

HudRendererLib is a client-side Fabric and NeoForge mod for Minecraft 26.3 that renders configurable Heads-Up Display (HUD) elements for other mods, using Cloth Config's AutoConfig.

## Features

- Text-only and custom HUD elements, with configurable positions and anchors
- A HUD Element Editor for selecting and dragging elements registered by other mods
- Shared padding, text colour, text shadows, width and backdrop settings, with per-element overrides
- Vanilla HUD layer anchors on both loaders
- Top-right elements move down while the game's status effect icons are showing, so the two don't overlap
- An element is drawn under the same conditions as its layer: F1 hides it with the rest of the HUD (except next to `SLEEP` and `SUBTITLES`, which the game keeps drawing), and it only appears when the game draws the layer, e.g. `HEALTH_BAR` only in survival/adventure mode and `HOTBAR` only outside spectator mode (`SPECTATOR_MENU` is the spectator hotbar)

## Requirements

- Minecraft 26.3
- Java 25+
- [Fabric Loader](https://fabricmc.net/use/) 0.19.5+ with [Fabric API](https://modrinth.com/mod/fabric-api) ([download the latest release](https://modrinth.com/mod/fabric-api/versions)), or [NeoForge](https://neoforged.net/) 26.3.0.99+
- [Cloth Config](https://modrinth.com/mod/cloth-config) 26.3.159+ ([download the latest release](https://modrinth.com/mod/cloth-config/versions))
- [Mod Menu](https://modrinth.com/mod/modmenu) (optional on Fabric, adds a config button in the mods list; [download the latest release](https://modrinth.com/mod/modmenu/versions))

## Commands/Keybinds

- `/hudelementeditor`, `Numpad Plus` - opens the HUD Element Editor
- `/hudrendererlibconfig`, `Numpad Enter` - opens the HudRendererLib Config Editor
- In the element editor: click to select, drag to move, arrow keys for precise movement, `Ctrl` for x5, `Shift` for x10, and `Space` to cycle alignment
- `Save & Close` saves positions, `Undo & Close` or `Escape` closes without saving

## Configuration

The config editor controls the screen margin, element padding, maximum text width, text shadows, text colour and backdrop opacity.

Show Vanilla Status Effects controls the game's status effect icons, and the top-right adjustment settings control whether and how far elements move down for them.

A mod that draws its own status effect display can hide the vanilla icons only while that display is on.

## Documentation

- [Development and API](docs/DEVELOPMENT.md) - dependency setup, config registration, text and custom elements, bounds for the editor, layer anchors and status effect integration
- [Publishing](docs/PUBLISHING.md) - publishing configuration
- [Release checklist](docs/RELEASE.md) - loader artifacts and release steps
- [Modrinth](docs/MODRINTH.md) - Modrinth publishing setup
