# Developing with HudRendererLib

## Setup

HudRendererLib 2.1.x targets Minecraft 26.3 on both loaders. The 1.0.x line is for Minecraft 26.2 and the 1.1.x line for Minecraft 26.3. See [Versions and key codes](#versions-and-key-codes) for the version table.

### Fabric Loom

HudRendererLib is published on [Maven Central](https://central.sonatype.com/artifact/io.github.brainage04/hudrendererlib/versions), where `<version>` is one of the listed versions:

```groovy
repositories {
    mavenCentral()
}

dependencies {
    implementation "io.github.brainage04:hudrendererlib:<version>"
}
```

### NeoForge with Architectury Loom

The NeoForge artifact is also published on Maven Central:

```groovy
repositories {
    mavenCentral()
}

dependencies {
    implementation "io.github.brainage04:hudrendererlib-neoforge:<version>"
}
```

For local workspace development, publish both loader artifacts to the sibling Maven repo with:

```bash
heavy -- ./gradlew --no-daemon :fabric:publishAllPublicationsToLocalRepository :neoforge:publishAllPublicationsToLocalRepository
```

The library version and supported Minecraft version are tracked separately in `gradle.properties`, `fabric.mod.json`, and `neoforge.mods.toml`. Check the loader-specific release metadata before using HudRendererLib with another Minecraft version.

For Fabric, register your config class in `onInitializeClient`. On NeoForge, make the same call from your client-only mod initialization path:

```java
@Override
public void onInitializeClient() {
    // ...

    HudRendererLib.register(ModConfig.class, GsonConfigSerializer::new);

    // ...
}
```

Where `ModConfig` is the name of your mod's config class.

This will automatically register the config class with both AutoConfig and HudRendererLib
and ensure the HUD Element Editor works properly after saving/loading.

From version 2.0.0, a subclass of `CoreSettings` needs a constructor without parameters, because Gson calls it when it loads the config. Without one, the HUD fails with an error that names the class.

HudRendererLib replaces missing, unknown and non-finite values in a config with their defaults when it loads the file. From version 2.0.0, it can only do that when plain Gson can read every field of the config class as its declared type. A field declared as `CoreSettings` that holds a subclass with its own settings is not repaired, so declare the subclass. For a config that plain Gson cannot handle, HudRendererLib tries your `validatePostLoad` on a second copy first, so it must be safe to run twice. If your mod registers its own serializer for a type that plain Gson cannot read, such as `java.util.regex.Pattern`, replace broken values in that serializer or in `validatePostLoad`. Otherwise HudRendererLib logs a warning that names the config, and does not draw elements whose settings are incomplete. It also refuses to save a NaN or an infinite number in such a config, so the file keeps its contents. It cannot check numbers inside the type that only your serializer can read, so check those yourself.

See the [AutoConfig wiki](https://shedaniel.gitbook.io/cloth-config/auto-config/creating-a-config-class) for details on how to create a config class.

To ensure that the config screen works properly, make sure to annotate all `CoreSettings` fields
in classes that implement `ICoreSettingsContainer` with `@ConfigEntry.Gui.CollapsibleObject`,
otherwise it will not appear in the config GUI! Here is an example of how to do this:
```java
public class ExampleHudConfig implements ICoreSettingsContainer {
    @ConfigEntry.Gui.CollapsibleObject
    public CoreSettings coreSettings;

    public ExampleHudConfig() {
        this.coreSettings = new CoreSettings("Example HUD", true, 5, 5, EnumElementAnchor.TOP_LEFT);
    }

    @Override
    public CoreSettings getCoreSettings() {
        return coreSettings;
    }

    @Override
    public void setCoreSettings(CoreSettings coreSettings) {
        this.coreSettings = coreSettings;
    }
}
```


Once you have registered a config object, you can register a basic (text-only) HUD element like so:
```java
public class ExampleHud implements IBasicCoreHudElement<ExampleHudConfig> {
    @Override
    public TextList getLines() {
        TextList lines = new TextList();

        // add stuff to lines here

        return lines;
    }

    @Override
    public ExampleHudConfig getElementConfig() {
        return getConfig().exampleHudConfig;
    }
}
```

or a custom HUD element like so:
```java
public class ExampleHud implements ICoreHudElement<ExampleHudConfig> {
    @Override
    public void render(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        CoreSettings settings = getElementConfig().getCoreSettings();
        int width = 100;
        int height = 24;
        int x = HudRenderer.getPosX(settings, width);
        int y = HudRenderer.getPosY(settings, height);
        HudRenderer.setElementBounds(settings, x, y, x + width, y + height);
        graphics.fill(x, y, x + width, y + height, 0x80000000);
        graphics.text(Minecraft.getInstance().font, "Example HUD", x + 4, y + 4, 0xFFFFFFFF);
    }

    @Override
    public ExampleHudConfig getElementConfig() {
        return getConfig().exampleHudConfig;
    }
}
```

Call `HudRenderer.setElementBounds(...)` on every rendered frame with the element's current screen-space bounds, including any padding.
The HUD Element Editor uses those bounds to select and drag custom elements. Text-only elements set them automatically.
`HudRenderer.textBoxHeight(...)` and `HudRenderer.textPadding(...)` give the size of a box around lines of text with the same space on all four sides. The font's own line height and text width count empty rows below the letters and an empty column behind them.

For padded custom layouts, pass the `ElementCorners` returned by `HudRenderer.getCornersWithPadding(...)` directly to `setElementBounds(...)`. It retains the padding information the editor needs when cycling the anchor.

If you wish to change the layer that a given element (basic or custom) is rendered with:
```java
    @Override
    public LayerInfo getLayerInfo() {
        return new LayerInfo(EnumVanillaHudLayer.CHAT, true);
    }
```

The first argument is the vanilla HUD layer to draw next to, and the second argument controls
whether the element renders before or after that layer. `EnumVanillaHudLayer` names every vanilla layer
the same way on both loaders. HudRendererLib maps it to Fabric's `VanillaHudElements` or NeoForge's
`VanillaGuiLayers`. `new LayerInfo(Identifier, boolean)` also accepts either loader's identifier
(e.g. `minecraft:scoreboard` or `minecraft:scoreboard_sidebar`). An identifier that names no vanilla
layer fails at registration with an error naming the element and the identifier.

An element is drawn under the same conditions as its layer on both loaders: F1 hides it with the rest
of the HUD (except next to `SLEEP` and `SUBTITLES`, which the game keeps drawing), and it only
appears when the game draws the layer, e.g. `HEALTH_BAR` only in survival/adventure mode and
`HOTBAR` only outside spectator mode (`SPECTATOR_MENU` is the spectator hotbar).

Once you have created a config and HUD class for your element, register the element in your `onInitializeClient` method like so:

```java
@Override
public void onInitializeClient() {
    // ...

    // register your config class first
    HudRendererLib.register(ModConfig.class, GsonConfigSerializer::new);

    // THEN register your HUD elements
    HudRendererLib.registerHudElement(new ExampleHud());

    // ...
}
```

Once you have done this, you may want to add keybinds and/or commands that open the config GUI.
You can use the built-in methods like so AFTER registering your main config class:
```java
@Override
public void onInitializeClient() {
    // ...

    // register your config class first
    HudRendererLib.register(ModConfig.class, GsonConfigSerializer::new);
    
    // THEN register your commands/keys
    // HUD elements can be registered before/after commands/keys as long as they are registered after the main config class
    HudRendererLib.registerConfigCommand(ModConfig.class, MOD_ID);
    HudRendererLib.registerConfigKey(ModConfig.class, SDLScancode.SDL_SCANCODE_KP_MINUS, MOD_ID, MOD_NAME);

    // ...
}
```

Where `MOD_ID` is the ID of your mod, `MOD_NAME` is its display name, and the SDL3 scancode (`org.lwjgl.sdl.SDLScancode`, the key codes Minecraft uses since 26.3. GLFW key codes no longer work) selects the default key.
The key is listed in the controls screen under your mod's own category, `HudRendererLib.getKeyCategory(MOD_ID)`. Use the same category for any other keys your mod registers so they appear together.
Provide the translations `key.<MOD_ID>.openConfig` for the key and `key.category.<MOD_ID>.keys` for the category title.

The HUD Element Editor can be accessed with `/hudelementeditor`, or the Numpad Plus key.
The HudRendererLib Config Editor can be accessed with `/hudrendererlibconfig`, or the Numpad Enter key.

For more examples, please see my mods that use this library:
- [BrainageHUD](https://github.com/brainage04/BrainageHUD/tree/master/src/main/java/com/github/brainage04/brainagehud)

## Numbers and text alignment

Every element follows two settings that players can change for all elements or for one: Number Spacing (off, spaces or leading zeros) and Text Alignment.

Text Alignment places the name and the value of each line in the element's box:

- Automatic: Edges for an element whose `listsNamesAndValues()` returns `true`, and otherwise the side of the screen that the element is anchored to
- Edges: the name at the left edge, the value at the right edge, at least three spaces apart
- Center: each line in the middle
- Left: each line on the left
- Right: each line on the right

With Edges, a line without a name goes to the left. End each name with a space, which counts as one of the three.

Build the lines with `NumberLines`, which applies both settings:

```java
@Override
public TextList getLines() {
    NumberLines lines = new NumberLines(getElementConfig().getCoreSettings());

    // often changes its width, so it always has room for the widest value
    lines.line("speed").label("Speed: ").value("%.2f".formatted(speed), "999.99").text(" m/s");

    // seldom changes its width, so it only has room for the value now
    lines.line("counts").label("Arrows: ").value("64");
    lines.line("counts").label("Snowballs: ").value("8");

    lines.line("state").text("Sprinting");
    return lines.build();
}
```

Number Spacing reserves the room for the widest values outside the text, never between a number and what follows it. With leading zeros, a number becomes as long as its widest value. Without one it becomes as long as the longest number at its place in the lines with the same name in `line(...)`. Add every line of the element to the same `NumberLines`, or the edges will not be those of the widest line.

Number Spacing is off and Text Alignment is Automatic by default. To give an element another number spacing, pass an `EnumNumberSpacingOverride` to the `CoreSettings` constructor.

At the edges, a value is at least three spaces behind its name. `leastGap(...)` on a line sets less, for the line that makes the element wide.

To make several elements equally wide, pass the largest of their `NumberLines.width()` to `build(...)`.

Players can hide the name of a line and change the gap behind it when the element lists that line in its settings, by the name in `line(...)`:

```java
coreSettings.elementOverrides.lines
        .with("counts")
        .with("position", true, 1); // the name is shown, with one space behind it
```

`withSize(name, percent)` lists text that your element draws itself in the size that `lines.size(name)` returns.

Your mod provides the translation `...coreSettings.elementOverrides.lines.<name>` for each.

`HudRenderer.renderElement(...)` places plain lines by the same setting. A line that is wider than the screen wraps. In a custom layout, `HudRenderer.alignContentX(...)` gives the X coordinate for content that is narrower than its element.

Your mod provides the translations `...coreSettings.elementOverrides.numberSpacing` and `...textAlignment`, both with a `.@Tooltip`, as for the other overrides.

## Text style

Text Style keeps text readable on a bright background, for all elements or for one:

- Shadow: the game's shadow
- Outline: the outline of a glowing sign
- Backdrop: a box behind the element, as dark as Backdrop Opacity, and the shadow. This is the default

`HudRenderer.renderElement(...)` applies it. A custom layout calls `HudRenderer.renderBackdrop(...)`, which draws nothing in the other two styles, and `HudRenderer.drawText(...)` for its text.

Your mod provides the translation `...coreSettings.elementOverrides.textStyle` with a `.@Tooltip`.

## Linked elements

An element can hang on the top, bottom, left or right side of another one, and then has no position of its own. Elements above each other are a stack, which is as wide as its widest element. When an element is off or has nothing to show, the next one takes its place. Players link and unlink elements by dragging them in the element editor.

To link an element by default, name the other one in its settings:

```java
public CoreSettings coreSettings =
        new CoreSettings("Speed HUD", true, 5, 5, EnumElementAnchor.TOP_LEFT)
                .linkedTo("Clock HUD", EnumLinkSide.BELOW);
```

The position counts when the other element is missing. Register an element after the one it hangs on, so that it follows a change of size in the same frame.

`HudRenderer.renderElement(...)` does all of this for lines of text. A custom element calls `HudRenderer.place(settings, width, height)` once in every frame with the size of its box, and draws in the box that it returns, which can be wider. It calls `HudRenderer.hide(settings)` when it has nothing to show. An element that sets its bounds with `HudRenderer.setElementBounds(...)` cannot be linked.

An element whose width depends on the free room beside it places itself at its least size, then draws larger and reports that with `HudRenderer.setGrownBounds(settings, box)`. It has to stay clear of the others itself.

A stack that is too high for its place gets lower first, then loses elements. `leastHeight(...)` and `heightWithin(...)` say how low an element can get, and `leaveOutOrder()` which one goes first. A stack that grows up from a bottom corner stands on a box that is already there, such as one beside the hotbar.

An element with the Center anchor whose `startsBelowCrosshair()` returns `true` starts one screen margin below the crosshair, whatever its height, and its Y coordinate moves it from there. While the crosshair is on a target that a weapon with a cooldown can hit, and for a second after that, it starts below the ready icon of the game's attack indicator. The indicator's bar alone moves nothing. While that coordinate and its X coordinate are 0, its stack ends above the game's hearts, armor and food, and leaves out elements that do not fit. The bar is drawn over the padding of the element, if the element is on a layer below the crosshair.

## The game's own HUD

A stack or an element that is closer than the screen margin to the game's status effect icons, a boss bar, the scoreboard, the subtitles, the hotbar with its off-hand slot and attack indicator, or the demo's remaining time moves to the nearest free place on its side of the screen. Elements with the same anchor that lie directly below each other move as one block. Elements that start level with each other do too if their `movesAsRow()` returns `true`. Those that find no place are not drawn for that time. A block at the bottom of the screen stays where it is if leaving out some of its elements is enough, except under the subtitles, where it moves first. An element whose `placesItself()` returns `true` is never moved, and finds what the game draws with `VanillaHud.collectDrawn(...)`. `leaveOutOrder()` says which elements of a block are left out first. Avoid Vanilla HUD in HudRendererLib's config editor turns this off. A custom element takes part when it gets its place from `HudRenderer.getPosX(...)` and `HudRenderer.getPosY(...)` and reports its bounds.

Show Vanilla Status Effects hides the icons for every mod.

A mod that draws its own status effect display can hide the vanilla icons only while that display is on:

```java
HudRendererLib.registerVanillaStatusEffectsHider(() -> getConfig().statusEffectHudConfig.coreSettings.enabled);
```

The icons are hidden while any registered supplier returns true, and top-right elements are not moved down for them.

## Layout checks

`LayoutChecks` lists what is wrong with the layout, in GUI units, for a client GameTest to fail on:

```java
List<String> faults = LayoutChecks.hudFaults();
faults.addAll(LayoutChecks.screenFaults(client.gui.screen()));
```

`hudFaults(...)` reads the elements that are shown. It reports two that overlap, one that leaves the window or covers the crosshair, the hearts, armor and food, or anything else the game drew in the last frame that elements make room for, and text that leaves its element. It leaves out the elements that you name, for one that others may cover. `screenFaults(...)` reports text that leaves the window, its button or its row of an `ObjectSelectionList`, and texts of one button or row that overlap. Call both on the client thread, at every GUI scale that you support.

Both draw everything once more where nothing is shown, so call them only in tests.

## Versions and key codes

| HudRendererLib | Minecraft |
|---|---|
| 1.0.x | 26.2 |
| 1.1.x | 26.3 |
| 2.0.x | 26.3 |
| 2.1.x | 26.3 |

- `registerConfigKey(Class, int, String, String)` takes an SDL3 scancode (`org.lwjgl.sdl.SDLScancode`) as its `int`, because Minecraft 26.3 reads keys through SDL3 and GLFW is not on the classpath
- `EnumVanillaHudLayer` has `INFO_BAR_FOREGROUND`, the contextual info bar drawn over `INFO_BAR`'s background
