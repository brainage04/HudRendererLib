package io.github.brainage04.hudrendererlib.gametest;

import com.google.gson.Gson;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;
import io.github.brainage04.hudrendererlib.HudRendererLib;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.CoreSettingsIdAssigner;
import io.github.brainage04.hudrendererlib.config.core.ElementCorners;
import io.github.brainage04.hudrendererlib.config.core.EnumElementAnchor;
import io.github.brainage04.hudrendererlib.config.core.EnumLinkSide;
import io.github.brainage04.hudrendererlib.config.core.EnumNumberSpacing;
import io.github.brainage04.hudrendererlib.config.core.EnumTextAlignment;
import io.github.brainage04.hudrendererlib.config.core.EnumTextStyle;
import io.github.brainage04.hudrendererlib.config.core.HudRendererLibConfig;
import io.github.brainage04.hudrendererlib.config.core.ICoreSettingsContainer;
import io.github.brainage04.hudrendererlib.config.overrides.core.EnumNumberSpacingOverride;
import io.github.brainage04.hudrendererlib.config.overrides.core.EnumTextAlignmentOverride;
import io.github.brainage04.hudrendererlib.config.overrides.core.EnumTextStyleOverride;
import io.github.brainage04.hudrendererlib.config.overrides.core.IntegerOverride;
import io.github.brainage04.hudrendererlib.hud.core.HudElementEditor;
import io.github.brainage04.hudrendererlib.hud.core.HudRenderer;
import io.github.brainage04.hudrendererlib.hud.core.IBasicCoreHudElement;
import io.github.brainage04.hudrendererlib.hud.core.ICoreHudElement;
import io.github.brainage04.hudrendererlib.hud.core.VanillaHud;
import io.github.brainage04.hudrendererlib.keys.ModKeys;
import io.github.brainage04.hudrendererlib.util.ConfigUtils;
import io.github.brainage04.hudrendererlib.util.EnumVanillaHudLayer;
import io.github.brainage04.hudrendererlib.util.LayerInfo;
import io.github.brainage04.hudrendererlib.util.NumberLines;
import io.github.brainage04.hudrendererlib.util.TextList;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.regex.Pattern;
import me.shedaniel.autoconfig.AutoConfig;
import me.shedaniel.autoconfig.AutoConfigClient;
import me.shedaniel.autoconfig.ConfigData;
import me.shedaniel.autoconfig.annotation.Config;
import me.shedaniel.autoconfig.serializer.ConfigSerializer;
import me.shedaniel.autoconfig.serializer.GsonConfigSerializer;
import me.shedaniel.clothconfig2.api.AbstractConfigListEntry;
import me.shedaniel.clothconfig2.api.ConfigBuilder;
import me.shedaniel.clothconfig2.api.ConfigEntryBuilder;
import me.shedaniel.clothconfig2.gui.widget.DynamicEntryListWidget;
import net.minecraft.client.AttackIndicatorStatus;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.LerpingBossEvent;
import net.minecraft.client.gui.components.toasts.TutorialToast;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.protocol.game.ClientboundBossEventPacket;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.ScoreHolder;
import net.minecraft.world.scores.criteria.ObjectiveCriteria;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector2ic;

public final class HudClientScenarios {
    public interface IDriver {
        void onClient(Consumer<Minecraft> action);

        void waitTicks(int ticks);
    }

    private static final List<String> ORDER = new ArrayList<>();
    private static final Probe BEFORE_FIRST = new Probe("before-first", true, 0);
    private static final Probe BEFORE_SECOND = new Probe("before-second", true, 1);
    private static final Probe AFTER_FIRST = new Probe("after-first", false, 2);
    private static final Probe AFTER_SECOND = new Probe("after-second", false, 3);
    private static boolean collectOrder;
    private static final TextProbe TEXT = new TextProbe();
    private static final PaddedProbe PADDED = new PaddedProbe();
    private static final List<LinkedProbe> LINKED =
            List.of(
                    new LinkedProbe(config -> config.linkedFirst, 60, 20),
                    new LinkedProbe(config -> config.linkedSecond, 90, 30),
                    new LinkedProbe(config -> config.linkedThird, 50, 20));

    /** Longer than the widest single pixel space, 256. */
    private static final String WIDE_HEADING = "The longest heading of them all ".repeat(4).strip();

    private static final int PROBE_WIDTH = 80;
    private static final String FIXTURE_CONFIG_NAME = "hudrendererlib-gametest";
    private static final int PROBE_HEIGHT = 16;
    private static int probeWidth = PROBE_WIDTH;
    private static int probeHeight = PROBE_HEIGHT;
    private static boolean probeIgnoresPadding;
    private static final boolean[] HIDE_EFFECTS = {false};

    private static final int EFFECT_TICKS = 2000;

    // Hud.java:491-515 and 680-722, BossHealthOverlay.java:57-76 (26.3)
    private static final int EFFECT_ROW_BOTTOM = 25;
    private static final int EFFECT_WIDTH = 25;
    private static final int BOSS_BAR_BOTTOM = 17;
    private static final int BOSS_BAR_HEIGHT = 19;

    /** A third of 15 lines, each 9 high, is below the middle (26.3 Hud.java:680-722). */
    private static final int SCOREBOARD_LOWER_PART = 45;

    private static final int SCOREBOARD_PADDING = 5;
    private static final int NARROW_WIDTH = 60;

    /** Half the hotbar's width (26.3 Hud.java:574) and the margin after it. */
    private static final int HOTBAR_SIDE = 91 + 5;

    /** Room for a line with its padding, and not for the long text. */
    private static final int SHORT_HEIGHT = 35;

    private static final String WIDEST_SCORE = "Player A: 100";
    private static final String OBJECTIVE = "scores";

    /** The game's own 170 (26.3 Tooltip.java:17) and the shadow. */
    private static final int WIDEST_TOOLTIP = 171;

    private static final int EDITOR_SIDE_PADDING = 3;

    /** They show for three seconds after their sound (26.3 SubtitleOverlay.java:51). */
    private static final int SUBTITLE_TICKS = 110;

    private static final int SUBTITLE_STEP = 5;
    private static final int SHORT_SUBTITLE_TICK = 30;

    /** The four elements in two frames. */
    private static final int ORDERED_ELEMENTS = 8;

    private static final int MOST_FRAME_TICKS = 200;

    private HudClientScenarios() {}

    private static boolean hasOrder(final IDriver driver) {
        final boolean[] hasOrder = new boolean[1];
        driver.onClient(client -> hasOrder[0] = ORDER.size() >= ORDERED_ELEMENTS);
        return hasOrder[0];
    }

    public static void run(final IDriver driver) {
        driver.onClient(
                client -> {
                    check(
                            client.player != null && client.level != null,
                            "Client world and player must be available");
                    if (client.gui.hud.isHidden()) {
                        client.gui.hud.toggle();
                    }
                    HudRendererLib.register(FixtureConfig.class, GsonConfigSerializer::new);
                    final var holder = AutoConfig.getConfigHolder(FixtureConfig.class);
                    holder.setConfig(new FixtureConfig());
                    // These deliberately register after the GUI-layer registration event on
                    // NeoForge.
                    HudRendererLib.registerHudElement(BEFORE_FIRST);
                    HudRendererLib.registerHudElement(BEFORE_SECOND);
                    HudRendererLib.registerHudElement(AFTER_FIRST);
                    HudRendererLib.registerHudElement(AFTER_SECOND);
                    HudRendererLib.registerHudElement(TEXT);
                    HudRendererLib.registerHudElement(PADDED);
                    LINKED.forEach(HudRendererLib::registerHudElement);
                    // A mod whose own serializer hides a missing HUD section from the repair.
                    HudRendererLib.register(
                            UnrepairedConfig.class,
                            (definition, type) -> new UnrepairedSerializer());
                    HudRendererLib.registerHudElement(
                            (ICoreHudElement<Settings>)
                                    () ->
                                            AutoConfig.getConfigHolder(UnrepairedConfig.class)
                                                    .getConfig()
                                                    .hud);
                    HudRendererLib.registerVanillaStatusEffectsHider(() -> HIDE_EFFECTS[0]);
                    HudElementEditor.populateCoreSettingsElements();
                    ConfigUtils.saveConfigClasses();
                    ORDER.clear();
                    collectOrder = true;
                });
        try {
            // a slow machine draws fewer frames than ticks
            for (int tick = 0; tick < MOST_FRAME_TICKS && !hasOrder(driver); tick++) {
                driver.waitTicks(1);
            }
            driver.onClient(
                    client -> {
                        check(
                                ORDER.size() >= ORDERED_ELEMENTS,
                                "Late-registered elements must actually render");
                        final List<String> expected =
                                List.of(
                                        "before-first",
                                        "before-second",
                                        "after-second",
                                        "after-first");
                        for (int i = 0; i < ORDER.size(); i++) {
                            check(
                                    ORDER.get(i).equals(expected.get(i % 4)),
                                    "Incorrect HUD extraction order: " + ORDER);
                        }
                        collectOrder = false;
                        BEFORE_FIRST.getElementConfig().getCoreSettings().enabled = false;
                    });
            assertStopped(driver, BEFORE_FIRST, "Disabled elements must not render");
            driver.onClient(
                    client -> BEFORE_FIRST.getElementConfig().getCoreSettings().enabled = true);
            assertRendering(driver, BEFORE_FIRST, "Re-enabled elements must resume rendering");
            driver.onClient(client -> client.gui.hud.toggle());
            assertStopped(driver, BEFORE_FIRST, "F1 must hide chat-attached elements");
            driver.onClient(client -> client.gui.hud.toggle());
            assertRendering(driver, BEFORE_FIRST, "Restoring the HUD must resume rendering");
            commandsAndKeys(driver);
            editorDrag(driver);
            configSaveAndUndo(driver);
            nestedSettings(driver);
            longTooltip(driver);
            editorTexts(driver);
            hiddenBehindSettings(driver);
            textWrapping(driver);
            numberSpacing(driver);
            textAlignment(driver);
            driver.onClient(HudClientScenarios::leastGap);
            driver.onClient(HudClientScenarios::textStyles);
            anchorCycles(driver);
            editorLifecycle(driver);
            editorReplacement(driver);
            oversizedDrags(driver);
            links(driver);
            missingElementName(driver);
            statusEffects(driver);
            vanillaHud(driver);
            System.out.println(
                    "HUD_CLIENT_SCENARIOS_PASS: registration/order, F1, enabled, commands/keys, editor, mouse buttons, resize, modifier keys, save/undo, nested settings, long tooltips, text wrapping, number spacing, text alignment, padded/unpadded anchor cycles, status effects");
        } finally {
            driver.onClient(
                    client -> {
                        collectOrder = false;
                        if (client.gui.hud.isHidden()) {
                            client.gui.hud.toggle();
                        }
                        if (client.gui.screen() instanceof HudElementEditor editor) {
                            editor.closeWithoutSaving();
                        }
                        for (Probe probe :
                                List.of(BEFORE_FIRST, BEFORE_SECOND, AFTER_FIRST, AFTER_SECOND)) {
                            probe.getElementConfig().getCoreSettings().enabled = false;
                        }
                        TEXT.getElementConfig().getCoreSettings().enabled = false;
                        PADDED.getElementConfig().getCoreSettings().enabled = false;
                        HIDE_EFFECTS[0] = false;
                    });
        }
    }

    private static void editorDrag(final IDriver driver) {
        driver.onClient(client -> client.setScreenAndShow(new HudElementEditor()));
        driver.waitTicks(4);
        driver.onClient(
                client -> {
                    final HudElementEditor editor = (HudElementEditor) client.gui.screen();
                    final CoreSettings settings = BEFORE_FIRST.getElementConfig().getCoreSettings();
                    final ElementCorners bounds =
                            HudElementEditor.CORE_SETTINGS_ELEMENTS.get(settings.elementId).corners;
                    check(
                            bounds.right - bounds.left == 80 && bounds.bottom - bounds.top == 16,
                            "Custom-rendered bounds must reach the editor");
                    final double x = bounds.left + 2;
                    final double y = bounds.top + 2;
                    final int oldX = settings.x;
                    final int oldY = settings.y;
                    editor.mouseClicked(mouse(InputConstants.MOUSE_BUTTON_RIGHT, x, y), false);
                    check(
                            editor.selectedElementIndex == CoreSettingsIdAssigner.INVALID_ID,
                            "A right click must not select an element");
                    editor.mouseClicked(mouse(x, y), false);
                    check(
                            editor.selectedElementIndex == settings.elementId,
                            "Click must select the custom HUD element");
                    editor.mouseDragged(
                            mouse(InputConstants.MOUSE_BUTTON_RIGHT, x + 12, y + 9), 12, 9);
                    check(
                            settings.x == oldX && settings.y == oldY,
                            "A right-button drag must not move the element");
                    editor.mouseDragged(mouse(x + 12, y + 9), 12, 9);
                    check(
                            settings.x == oldX + 12 && settings.y == oldY + 9,
                            "Dragging must move the selected element");
                    BEFORE_FIRST.getElementConfig().getCoreSettings().enabled = false;
                    check(
                            editor.mouseInElement(x, y) != settings.elementId,
                            "Disabled elements must not remain selectable");
                    BEFORE_FIRST.getElementConfig().getCoreSettings().enabled = true;
                    editor.resize(600, 400);
                    checkButtons(editor);
                    editor.resize(320, 240);
                    checkButtons(editor);
                    editor.closeWithoutSaving();
                });
    }

    /**
     * Undo and Save share the first row with one width, Help spans both below them, and the longer
     * text has the 6 px beside it that a 20 px button leaves above it.
     */
    private static void checkButtons(final HudElementEditor editor) {
        final Button undo = editor.button1;
        final Button save = editor.button2;
        final Button help = editor.helpButton;
        final int textWidth =
                Math.max(
                        Minecraft.getInstance().font.width(undo.getMessage()),
                        Minecraft.getInstance().font.width(save.getMessage()));
        check(
                editor.children().containsAll(List.of(undo, save, help)),
                "The editor buttons must be on the screen");
        check(
                undo.getWidth() == textWidth + 12 && save.getWidth() == undo.getWidth(),
                "The Undo and Save buttons are %d and %d wide, expected %d"
                        .formatted(undo.getWidth(), save.getWidth(), textWidth + 12));
        check(
                save.getY() == undo.getY() && help.getY() - undo.getBottom() == 4,
                "Help must sit 4 px below the row of Undo and Save");
        check(
                save.getX() - undo.getRight() == 4
                        && help.getX() == undo.getX()
                        && help.getRight() == save.getRight(),
                "Help must be as wide as Undo, the gap and Save together");
        check(
                help.getX() >= 0 && help.getRight() <= editor.width,
                "The editor buttons must stay on a screen %d wide".formatted(editor.width));
        check(
                Math.abs(help.getX() + help.getWidth() / 2 - editor.width / 2) <= 1
                        && help.getBottom() == editor.height - 20,
                "The editor buttons must be centered above the hotbar");
    }

    private static MouseButtonEvent mouse(final double x, final double y) {
        return mouse(InputConstants.MOUSE_BUTTON_LEFT, x, y);
    }

    private static MouseButtonEvent mouse(final int button, final double x, final double y) {
        return new MouseButtonEvent(x, y, new MouseButtonInfo(button, 0));
    }

    private static void assertStopped(
            final IDriver driver, final Probe probe, final String message) {
        final int[] before = new int[1];
        driver.onClient(client -> before[0] = probe.renders);
        driver.waitTicks(5);
        driver.onClient(client -> check(probe.renders == before[0], message));
    }

    private static void commandsAndKeys(final IDriver driver) {
        driver.onClient(client -> client.player.connection.sendCommand("hudelementeditor"));
        driver.waitTicks(4);
        driver.onClient(
                client -> {
                    check(
                            client.gui.screen() instanceof HudElementEditor,
                            "/hudelementeditor must open the editor");
                    ((HudElementEditor) client.gui.screen()).closeWithoutSaving();
                    client.player.connection.sendCommand("hudrendererlibconfig");
                });
        driver.waitTicks(4);
        driver.onClient(
                client -> {
                    check(
                            client.gui.screen() != null
                                    && client.gui
                                            .screen()
                                            .getClass()
                                            .getName()
                                            .startsWith("me.shedaniel.clothconfig2."),
                            "/hudrendererlibconfig must open Cloth Config");
                    client.gui.screen().onClose();
                    check(
                            ModKeys.OPEN_ELEMENT_EDITOR
                                    .getDefaultKey()
                                    .getName()
                                    .equals("key.keyboard.keypad.add"),
                            "Editor key must default to Numpad Plus");
                    KeyMapping.click(ModKeys.OPEN_ELEMENT_EDITOR.getDefaultKey());
                });
        driver.waitTicks(4);
        driver.onClient(
                client -> {
                    check(
                            client.gui.screen() instanceof HudElementEditor,
                            "Editor key must open the editor");
                    ((HudElementEditor) client.gui.screen()).closeWithoutSaving();
                    final KeyMapping configKey =
                            ModKeys.OPEN_CONFIG_KEY_MAP.entrySet().stream()
                                    .filter(
                                            entry ->
                                                    entry.getValue()
                                                            == io.github.brainage04.hudrendererlib
                                                                    .config.core
                                                                    .HudRendererLibConfig.class)
                                    .findFirst()
                                    .orElseThrow()
                                    .getKey();
                    check(
                            configKey.getDefaultKey().getName().equals("key.keyboard.keypad.enter"),
                            "Config key must default to Numpad Enter");
                    KeyMapping.click(configKey.getDefaultKey());
                });
        driver.waitTicks(4);
        driver.onClient(
                client -> {
                    check(
                            client.gui.screen() != null
                                    && client.gui
                                            .screen()
                                            .getClass()
                                            .getName()
                                            .startsWith("me.shedaniel.clothconfig2."),
                            "Config key must open Cloth Config");
                    client.gui.screen().onClose();
                });
    }

    private static void configSaveAndUndo(final IDriver driver) {
        driver.onClient(
                client -> {
                    final CoreSettings settings = BEFORE_FIRST.getElementConfig().getCoreSettings();
                    settings.x = 20;
                    settings.y = 24;
                    settings.elementAnchor = EnumElementAnchor.TOP_LEFT;
                    ConfigUtils.saveConfigClasses();
                    client.setScreenAndShow(new HudElementEditor());
                });
        driver.waitTicks(3);
        driver.onClient(
                client -> {
                    final HudElementEditor editor = (HudElementEditor) client.gui.screen();
                    final CoreSettings settings = BEFORE_FIRST.getElementConfig().getCoreSettings();
                    editor.selectedElementIndex = settings.elementId;
                    editor.setFocused(editor.button1);
                    // SDL modifier bits: left Shift 0x1, right Shift 0x2, left Ctrl 0x40, right
                    // Ctrl 0x80.
                    final int[][] steps = {
                        {0, 1},
                        {0x1, 10},
                        {0x2, 10},
                        {0x40, 5},
                        {0x80, 5},
                        {0x1 | 0x40, 50},
                        {0x2 | 0x80, 50}
                    };
                    for (int[] step : steps) {
                        settings.x = 20;
                        editor.keyPressed(new KeyEvent(InputConstants.KEY_RIGHT, 0, step[0]));
                        check(
                                settings.x == 20 + step[1] && settings.y == 24,
                                "Right with modifiers 0x%x must move %d pixels, moved %d"
                                        .formatted(step[0], step[1], settings.x - 20));
                    }
                    final int x = HudRenderer.getPosX(settings, 80);
                    final int y = HudRenderer.getPosY(settings, 16);
                    editor.keyPressed(new KeyEvent(InputConstants.KEY_SPACE, 0, 0));
                    check(
                            settings.elementAnchor == EnumElementAnchor.TOP,
                            "Space must cycle the anchor");
                    check(
                            HudRenderer.getPosX(settings, 80) == x
                                    && HudRenderer.getPosY(settings, 16) == y,
                            "Cycling the anchor must preserve screen position");
                    check(
                            client.gui.screen() == editor
                                    && BEFORE_FIRST.getElementConfig().getCoreSettings()
                                            == settings,
                            "Editing shortcuts must not activate a focused close button or reload the config");
                    final int savedX = settings.x;
                    editor.onClose();
                    settings.x = -500;
                    ConfigUtils.loadConfigClasses();
                    final CoreSettings loaded = BEFORE_FIRST.getElementConfig().getCoreSettings();
                    check(loaded.x == savedX, "Saving the editor must persist its position");
                    check(
                            loaded.elementAnchor == EnumElementAnchor.TOP,
                            "Saving must persist its anchor");
                    check(
                            HudElementEditor.CORE_SETTINGS_ELEMENTS.get(loaded.elementId)
                                            .coreSettings
                                    == loaded,
                            "Reload must rebuild the editor map with the new settings objects");
                    client.setScreenAndShow(new HudElementEditor());
                    BEFORE_FIRST.getElementConfig().getCoreSettings().x = 1234;
                    ((HudElementEditor) client.gui.screen()).closeWithoutSaving();
                    check(
                            BEFORE_FIRST.getElementConfig().getCoreSettings().x == savedX,
                            "Undo must restore the saved position");
                });
    }

    private static void nestedSettings(final IDriver driver) {
        final List<AbstractConfigListEntry<Integer>> settings = new ArrayList<>();
        driver.onClient(client -> client.setScreenAndShow(nestedScreen(settings)));
        driver.waitTicks(5);
        driver.onClient(
                client -> {
                    final Screen screen = client.gui.screen();
                    final AbstractConfigListEntry<Integer> slider = settings.getFirst();
                    final AbstractConfigListEntry<Integer> field = settings.getLast();
                    for (int round = 1; round <= 2; round++) {
                        final AbstractWidget bar = (AbstractWidget) slider.children().getFirst();
                        final int y = bar.getY() + bar.getHeight() / 2;
                        final MouseButtonEvent end = leftButton(bar.getRight(), y);
                        screen.mouseClicked(leftButton(bar.getX() + bar.getWidth() / 4, y), false);
                        check(
                                slider.getValue() > 0 && slider.getValue() < 100,
                                "Click %d must set the nested slider".formatted(round));
                        screen.mouseDragged(end, bar.getWidth(), 0);
                        screen.mouseReleased(end);
                        check(
                                slider.getValue() == 100,
                                "Drag %d must move the nested slider to 100, got %d"
                                        .formatted(round, slider.getValue()));

                        final AbstractWidget text = (AbstractWidget) field.children().getFirst();
                        final MouseButtonEvent click =
                                leftButton(text.getRight() - 2, text.getY() + text.getHeight() / 2);
                        screen.mouseClicked(click, false);
                        screen.mouseReleased(click);
                        screen.charTyped(new CharacterEvent('7'));
                        final int typed = round == 1 ? 57 : 577;
                        check(
                                field.getValue() == typed,
                                "The nested field must read %d after typing, got %d"
                                        .formatted(typed, field.getValue()));
                    }
                    client.setScreenAndShow(null);
                });
        driver.waitTicks(2);
    }

    private static Screen nestedScreen(final List<AbstractConfigListEntry<Integer>> settings) {
        final ConfigBuilder builder = ConfigBuilder.create().setTitle(Component.literal("Nested"));
        final ConfigEntryBuilder entries = builder.entryBuilder();
        settings.add(entries.startIntSlider(Component.literal("Slider"), 0, 0, 100).build());
        settings.add(entries.startIntField(Component.literal("Field"), 5).build());
        final var inner = entries.startSubCategory(Component.literal("Inner")).setExpanded(true);
        inner.addAll(settings);
        final var outer = entries.startSubCategory(Component.literal("Outer")).setExpanded(true);
        outer.add(inner.build());
        builder.getOrCreateCategory(Component.literal("Category")).addEntry(outer.build());
        return builder.build();
    }

    private static void longTooltip(final IDriver driver) {
        final int[] usual = new int[3];
        driver.onClient(
                client -> {
                    usual[0] = client.getWindow().getScreenWidth();
                    usual[1] = client.getWindow().getScreenHeight();
                    usual[2] = client.options.guiScale().get();
                });
        for (int scale = 2; scale <= 3; scale++) {
            final int guiScale = scale;
            showAt(driver, 1920, 1080, guiScale);
            driver.onClient(
                    client ->
                            client.setScreenAndShow(
                                    AutoConfigClient.getConfigScreen(
                                                    HudRendererLibConfig.class, null)
                                            .get()));
            driver.waitTicks(5);
            driver.onClient(client -> checkLongTooltip(client, guiScale));
        }
        showAt(driver, usual[0], usual[1], usual[2]);
    }

    private static void showAt(
            final IDriver driver, final int width, final int height, final int guiScale) {
        driver.onClient(client -> client.getWindow().setWindowed(width, height));
        driver.waitTicks(5);
        driver.onClient(
                client -> {
                    client.options.guiScale().set(guiScale);
                    client.resizeGui();
                });
        driver.waitTicks(2);
    }

    private static void checkLongTooltip(final Minecraft client, final int guiScale) {
        check(
                client.getWindow().getGuiScale() == guiScale,
                "The GUI scale must be %d, is %s"
                        .formatted(guiScale, client.getWindow().getGuiScale()));
        final Screen screen = client.gui.screen();
        final int before = textWidths(client, screen, 0, 0).size();
        final AbstractWidget reset = textAlignmentReset(screen);
        final List<Integer> widths = textWidths(client, screen, screen.width / 2, reset.getY() + 5);
        check(
                widths.size() > before + 1 && Collections.max(widths) <= WIDEST_TOOLTIP,
                "At GUI scale %d a long tooltip must wrap, got %d lines, the widest %d"
                        .formatted(guiScale, widths.size() - before, Collections.max(widths)));
        client.setScreenAndShow(null);
    }

    private static void hiddenBehindSettings(final IDriver driver) {
        driver.onClient(
                client ->
                        client.setScreenAndShow(
                                AutoConfigClient.getConfigScreen(HudRendererLibConfig.class, null)
                                        .get()));
        driver.waitTicks(5);
        assertStopped(driver, BEFORE_FIRST, "A settings screen must hide the elements behind it");
        driver.onClient(client -> client.setScreenAndShow(new HudElementEditor()));
        assertRendering(driver, BEFORE_FIRST, "The element editor must show the elements");
        driver.onClient(client -> ((HudElementEditor) client.gui.screen()).closeWithoutSaving());
    }

    private static void editorTexts(final IDriver driver) {
        driver.onClient(client -> client.setScreenAndShow(new HudElementEditor()));
        driver.waitTicks(5);
        driver.onClient(
                client -> {
                    final HudElementEditor editor = (HudElementEditor) client.gui.screen();
                    final Button help = editor.helpButton;
                    checkCentred(
                            client,
                            editor,
                            "help",
                            List.of(
                                    "HUD Element Editor",
                                    "Click to select",
                                    "Hold click and drag to move",
                                    "Drop beside another to link",
                                    "Drag away to unlink",
                                    "Arrow keys for precise movement",
                                    "Ctrl = x5, Shift = x10",
                                    "Space to cycle anchor",
                                    "Escape to close without saving"),
                            help.getX() + 1,
                            help.getY() + 1);
                    final CoreSettings settings = PADDED.getElementConfig().getCoreSettings();
                    final ElementCorners bounds =
                            HudElementEditor.CORE_SETTINGS_ELEMENTS.get(settings.elementId).corners;
                    checkCentred(
                            client,
                            editor,
                            "details",
                            null,
                            (bounds.left + bounds.right) / 2,
                            (bounds.top + bounds.bottom) / 2);
                    editor.closeWithoutSaving();
                });
    }

    /**
     * Checks the lines and the box around them that the editor hands to the game's tooltip. The box
     * stands in the middle above the buttons, also over an element.
     */
    private static void checkCentred(
            final Minecraft client,
            final HudElementEditor editor,
            final String name,
            final @Nullable List<String> expected,
            final int mouseX,
            final int mouseY) {
        final List<FormattedCharSequence> rows = new ArrayList<>();
        final int width = 100;
        final int height = 60;
        final int left = (editor.width - width) / 2;
        final int bottom = editor.button1.getY() - 6;
        final CoreSettings covered = TEXT.getElementConfig().getCoreSettings();
        HudElementEditor.CORE_SETTINGS_ELEMENTS.get(covered.elementId).corners =
                new ElementCorners(left, bottom - height, left + width, bottom);
        final GuiGraphicsExtractor graphics =
                new GuiGraphicsExtractor(client, new GuiRenderState(), mouseX, mouseY) {
                    @Override
                    public void setTooltipForNextFrame(
                            final Font font,
                            final List<FormattedCharSequence> tooltip,
                            final ClientTooltipPositioner positioner,
                            final int x,
                            final int y,
                            final boolean replaceExisting) {
                        rows.addAll(tooltip);
                        final Vector2ic place =
                                positioner.positionTooltip(
                                        editor.width, editor.height, x, y, width, height);
                        check(
                                place.x() == left && place.y() == bottom - height,
                                "The editor's %s must stand in the middle above the buttons, at %d,%d, got %d,%d"
                                        .formatted(
                                                name, left, bottom - height, place.x(), place.y()));
                    }
                };
        editor.extractRenderState(graphics, mouseX, mouseY, 0);
        final List<String> texts = new ArrayList<>();
        final Set<Integer> widths = new HashSet<>();
        for (FormattedCharSequence row : rows) {
            final StringBuilder text = new StringBuilder();
            final int[] sides = new int[2];
            row.accept(
                    (_, style, character) -> {
                        if (character >= '\u2000' && character <= '\u2008') {
                            sides[text.isEmpty() ? 0 : 1] +=
                                    client.font.width(
                                            FormattedCharSequence.codepoint(character, style));
                        } else {
                            text.appendCodePoint(character);
                        }
                        return true;
                    });
            texts.add(text.toString());
            widths.add(client.font.width(row));
            check(
                    sides[0] >= EDITOR_SIDE_PADDING && Math.abs(sides[0] - sides[1]) <= 1,
                    "The editor's %s must be centered, \"%s\" has %d and %d pixels beside it"
                            .formatted(name, text, sides[0], sides[1]));
        }
        check(
                widths.size() == 1,
                "The lines of the editor's %s must fill its box, they are %s wide"
                        .formatted(name, widths));
        check(
                expected == null || texts.equals(expected),
                "The editor's %s must break its lines like %s, got %s"
                        .formatted(name, expected, texts));
    }

    private static AbstractWidget textAlignmentReset(final Screen screen) {
        final Component name =
                Component.translatable("text.autoconfig.hudrendererlib.option.textAlignment");
        for (var child : screen.children()) {
            if (child instanceof DynamicEntryListWidget<?> list) {
                for (var entry : list.children()) {
                    if (entry instanceof AbstractConfigListEntry<?> setting
                            && setting.getFieldName().getString().equals(name.getString())) {
                        return (AbstractWidget) setting.children().getLast();
                    }
                }
            }
        }
        throw new AssertionError("The settings screen has no " + name.getString());
    }

    private static List<Integer> textWidths(
            final Minecraft client, final Screen screen, final int mouseX, final int mouseY) {
        final GuiRenderState drawn = new GuiRenderState();
        screen.extractRenderStateWithTooltipAndSubtitles(
                new GuiGraphicsExtractor(client, drawn, mouseX, mouseY), mouseX, mouseY, 0);
        final List<Integer> widths = new ArrayList<>();
        drawn.forEachText(
                text -> {
                    if (text.bounds() != null) {
                        widths.add(text.bounds().width());
                    }
                });
        return widths;
    }

    private static MouseButtonEvent leftButton(final double x, final double y) {
        return new MouseButtonEvent(x, y, new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0));
    }

    private static void textWrapping(final IDriver driver) {
        final int[] originalHeight = new int[1];
        driver.onClient(
                client -> {
                    final CoreSettings settings = TEXT.getElementConfig().getCoreSettings();
                    settings.elementOverrides.maxWidth.enabled = true;
                    settings.elementOverrides.maxWidth.value = 0;
                    settings.elementOverrides.padding.enabled = true;
                    settings.elementOverrides.padding.value = 3;
                });
        driver.waitTicks(4);
        driver.onClient(
                client -> {
                    final CoreSettings settings = TEXT.getElementConfig().getCoreSettings();
                    final ElementCorners bounds =
                            HudElementEditor.CORE_SETTINGS_ELEMENTS.get(settings.elementId).corners;
                    originalHeight[0] = bounds.bottom - bounds.top;
                    settings.elementOverrides.maxWidth.value = 45;
                });
        driver.waitTicks(4);
        driver.onClient(
                client -> {
                    final CoreSettings settings = TEXT.getElementConfig().getCoreSettings();
                    final ElementCorners bounds =
                            HudElementEditor.CORE_SETTINGS_ELEMENTS.get(settings.elementId).corners;
                    check(
                            bounds.right - bounds.left <= 45 + 12,
                            "Wrapped text must respect maximum width plus padding");
                    check(
                            bounds.bottom - bounds.top > originalHeight[0],
                            "Wrapping must increase the text element's height");
                });
    }

    private static void numberSpacing(final IDriver driver) {
        driver.onClient(
                client -> {
                    final CoreSettings settings =
                            new CoreSettings("Numbers", true, 0, 0, EnumElementAnchor.TOP_RIGHT);
                    final HudRendererLibConfig global = ConfigUtils.getConfig();
                    final int reserved = client.font.width("000.0");

                    check(
                            numbers(settings)
                                    .equals(List.of("X: 7.5", "Tea: 3", "Bread: 12", "on")),
                            "Numbers must have no spacing by default");
                    final int gap = client.font.width("  ");
                    settings.elementOverrides.textAlignment = EnumTextAlignmentOverride.EDGES;
                    check(
                            lineWidths(client, settings)
                                    .equals(
                                            Collections.nCopies(
                                                    3, client.font.width("Bread: 12") + gap)),
                            "Edges must leave three spaces in the widest line, gave "
                                    + lineWidths(client, settings));
                    global.numberSpacing = EnumNumberSpacing.SPACES;
                    final int roomy = client.font.width("X: ") + gap + reserved;
                    check(
                            lineWidths(client, settings)
                                    .equals(
                                            Collections.nCopies(
                                                    3,
                                                    Math.max(
                                                            roomy,
                                                            client.font.width("Bread: 12") + gap))),
                            "The edges must have room for the widest number, gave "
                                    + lineWidths(client, settings));
                    final NumberLines rotation = new NumberLines(settings);
                    rotation.line("rotation")
                            .label("Rotation: ")
                            .value("5.0", "-180.0")
                            .text(" / ")
                            .value("0.0", "-90.0");
                    check(
                            rotation.build().getFirst().getString().endsWith("5.0 / 0.0"),
                            "Room for a longer number must not show between the numbers");
                    final int widestLine =
                            Math.max(
                                    client.font.width("X: ") + reserved,
                                    client.font.width("Bread: 12"));
                    settings.elementOverrides.textAlignment = EnumTextAlignmentOverride.LEFT;
                    check(
                            numberLines(settings).getFirst().getString().startsWith("X: 7.5")
                                    && lineWidths(client, settings)
                                            .equals(Collections.nCopies(3, widestLine)),
                            "On the left the room must go behind the line");
                    settings.elementOverrides.textAlignment = EnumTextAlignmentOverride.RIGHT;
                    check(
                            numberLines(settings).getFirst().getString().endsWith("X: 7.5")
                                    && lineWidths(client, settings)
                                            .equals(Collections.nCopies(3, widestLine)),
                            "On the right the room must go in front of the line");
                    settings.elementOverrides.textAlignment = EnumTextAlignmentOverride.CENTER;
                    for (String widest : List.of("7l", "10")) {
                        final int width = client.font.width("X: " + widest);
                        for (String value : List.of("7", widest)) {
                            final NumberLines centred = new NumberLines(settings);
                            centred.line("centred").label("X: ").value(value, widest);
                            final Component line = centred.build().getFirst();
                            final String text = line.getString();
                            final int before =
                                    client.font.width(
                                            Component.literal(text.substring(0, text.indexOf('X')))
                                                    .withStyle(
                                                            line.getSiblings()
                                                                    .getFirst()
                                                                    .getStyle()));
                            check(
                                    client.font.width(line) == width
                                            && before
                                                    == (width - client.font.width("X: " + value))
                                                            / 2,
                                    "Center must keep the width of %s and center %s in it"
                                            .formatted(widest, value));
                        }
                    }
                    settings.elementOverrides.maxWidth =
                            new IntegerOverride(true, client.font.width("X: 7.5") + 3);
                    for (EnumTextAlignmentOverride alignment : EnumTextAlignmentOverride.values()) {
                        settings.elementOverrides.textAlignment = alignment;
                        final NumberLines narrow = new NumberLines(settings);
                        narrow.line("narrow").label("X: ").value("7.5", "000.0");
                        final Component line = narrow.build(narrow.width() * 2).getFirst();
                        check(
                                client.font
                                                        .split(
                                                                line,
                                                                settings.elementOverrides
                                                                        .maxWidth
                                                                        .value)
                                                        .size()
                                                == 1
                                        && line.getString()
                                                .replaceAll("[\u2000-\u2008]", "")
                                                .equals("X: 7.5"),
                                "Room for longer numbers must stay within the maximum width");
                    }
                    settings.elementOverrides.maxWidth = new IntegerOverride(false, 0);
                    settings.elementOverrides.textAlignment = EnumTextAlignmentOverride.RIGHT;
                    settings.elementOverrides.numberSpacing = EnumNumberSpacingOverride.FILL;
                    check(
                            numbers(settings)
                                    .equals(List.of("X: 007.5", "Tea: 03", "Bread: 12", "on")),
                            "Fill must add leading zeros, gave " + numbers(settings));
                    settings.elementOverrides.numberSpacing = EnumNumberSpacingOverride.OFF;
                    check(
                            numbers(settings).get(1).equals("Tea: 3"),
                            "An element that is off must not follow the global setting");
                    settings.elementOverrides.numberSpacing = EnumNumberSpacingOverride.SPACES;
                    final NumberLines counts = new NumberLines(settings);
                    counts.line("counts").label("Tea: ").value("3").text(" ").value("4", "0");
                    counts.line("counts").label("Golden: ").value("120").text(" ").value("56", "0");
                    counts.build();
                    counts.truncate(1);
                    check(
                            client.font.width(counts.build().getFirst())
                                    == client.font.width("Tea: 3 4"),
                            "Dropped lines must not widen the others");
                    settings.elementOverrides.numberSpacing = EnumNumberSpacingOverride.FILL;
                    final NumberLines units = new NumberLines(settings);
                    units.line("units").label("CPU: ").value("7", "100").text("%");
                    units.line("units").label("GPU: ").value("7.5", "999.9").text(" ms");
                    final List<String> filled =
                            units.build().stream()
                                    .map(line -> line.getString().replaceAll("[\u2000-\u2008]", ""))
                                    .toList();
                    check(
                            filled.equals(List.of("CPU: 007%", "GPU: 007.5 ms")),
                            "A number must fill its own width, gave " + filled);
                    settings.elementOverrides.numberSpacing = EnumNumberSpacingOverride.SPACES;
                    final NumberLines bold = new NumberLines(settings);
                    bold.line("bold").style(Style.EMPTY.withBold(true)).value("7", "1");
                    bold.line("bold").style(Style.EMPTY.withBold(true)).value("777", "1");
                    final List<Integer> boldEnds =
                            bold.build().stream().map(client.font::width).toList();
                    check(
                            boldEnds.getFirst().equals(boldEnds.getLast()),
                            "Bold numbers must end in one column, ended at " + boldEnds);
                    global.numberSpacing = EnumNumberSpacing.OFF;
                });
    }

    private static void textAlignment(final IDriver driver) {
        driver.onClient(
                client -> {
                    final CoreSettings settings =
                            new CoreSettings("Sides", true, 0, 0, EnumElementAnchor.TOP_RIGHT);
                    final int x = client.font.width("X: ");
                    final int bread = client.font.width("Bread: ");
                    final int twelve = client.font.width("12");
                    final int wide = client.font.width(WIDE_HEADING);

                    ConfigUtils.getConfig().textAlignment = EnumTextAlignment.EDGES;
                    final int seven = client.font.width("7");
                    final int listWidth = client.font.width("List");

                    checkSides(client, settings, List.of(0, wide, 0, wide, 0, wide, 0, listWidth));
                    settings.elementOverrides.textAlignment = EnumTextAlignmentOverride.CENTER;
                    final int sevenStart = (wide - x - seven) / 2;
                    final int twelveStart = (wide - bread - twelve) / 2;
                    checkSides(
                            client,
                            settings,
                            List.of(
                                    sevenStart,
                                    sevenStart + x + seven,
                                    twelveStart,
                                    twelveStart + bread + twelve,
                                    0,
                                    wide,
                                    (wide - listWidth) / 2,
                                    (wide - listWidth) / 2 + listWidth));
                    settings.elementOverrides.textAlignment = EnumTextAlignmentOverride.LEFT;
                    checkSides(
                            client,
                            settings,
                            List.of(0, x + seven, 0, bread + twelve, 0, wide, 0, listWidth));
                    settings.elementOverrides.textAlignment = EnumTextAlignmentOverride.RIGHT;
                    checkSides(
                            client,
                            settings,
                            List.of(
                                    wide - x - seven,
                                    wide,
                                    wide - bread - twelve,
                                    wide,
                                    0,
                                    wide,
                                    wide - listWidth,
                                    wide));

                    settings.elementOverrides.textAlignment = EnumTextAlignmentOverride.GLOBAL;
                    ConfigUtils.getConfig().textAlignment = EnumTextAlignment.AUTOMATIC;
                    final Map<EnumElementAnchor, EnumTextAlignment> sides =
                            new EnumMap<>(EnumElementAnchor.class);
                    for (EnumElementAnchor anchor : EnumElementAnchor.values()) {
                        settings.elementAnchor = anchor;
                        sides.put(anchor, HudRendererLib.getTextAlignment(settings));
                    }
                    check(
                            sides.get(EnumElementAnchor.BOTTOM_LEFT) == EnumTextAlignment.LEFT
                                    && sides.get(EnumElementAnchor.TOP) == EnumTextAlignment.CENTER
                                    && sides.get(EnumElementAnchor.TOP_RIGHT)
                                            == EnumTextAlignment.RIGHT,
                            "Automatic must be the side of the anchor, was " + sides);
                    settings.listsNamesAndValues = true;
                    final NumberLines list = new NumberLines(settings);
                    list.line("counts").label("Water Creatures: ").value("0");
                    check(
                            client.font.width(list.build().getFirst())
                                    == client.font.width("Water Creatures: 0")
                                            + client.font.width("  "),
                            "Automatic must leave three spaces in a list of names and values");
                    check(
                            HudRendererLib.getTextAlignment(
                                                    PADDED.getElementConfig().getCoreSettings())
                                            == EnumTextAlignment.EDGES
                                    && HudRendererLib.getTextAlignment(
                                                    TEXT.getElementConfig().getCoreSettings())
                                            != EnumTextAlignment.EDGES,
                            "Only the element that says so must be a list of names and values");
                });
    }

    /** A wide line with a smaller least gap makes the element no wider than it needs. */
    private static void leastGap(final Minecraft client) {
        final CoreSettings settings =
                new CoreSettings("Least gap", true, 0, 0, EnumElementAnchor.TOP_LEFT);
        settings.elementOverrides.textAlignment = EnumTextAlignmentOverride.EDGES;
        final NumberLines lines = new NumberLines(settings);
        lines.line("wide").label("X: ").leastGap(1).value("-1234.5");
        lines.line("short").label("C: ").value("1");
        final int width = client.font.width("X: -1234.5");
        for (Component line : lines.build()) {
            check(
                    client.font.width(line) == width
                            && Character.isDigit(
                                    line.getString().charAt(line.getString().length() - 1)),
                    "Both values must end at the edge of the wide line, " + width);
        }
    }

    /** Each style draws what it names, for all elements and for one. */
    private static void textStyles(final Minecraft client) {
        final HudRendererLibConfig config = ConfigUtils.getConfig();
        final CoreSettings settings = TEXT.getElementConfig().getCoreSettings();
        final EnumTextStyle original = config.textStyle;
        try {
            for (EnumTextStyle style : EnumTextStyle.values()) {
                config.textStyle = style;
                settings.elementOverrides.textStyle = EnumTextStyleOverride.GLOBAL;
                checkTextStyle(client, settings, style);
                config.textStyle = EnumTextStyle.SHADOW;
                settings.elementOverrides.textStyle = EnumTextStyleOverride.valueOf(style.name());
                checkTextStyle(client, settings, style);
            }
        } finally {
            config.textStyle = original;
            settings.elementOverrides.textStyle = EnumTextStyleOverride.GLOBAL;
        }
    }

    private static void checkTextStyle(
            final Minecraft client, final CoreSettings settings, final EnumTextStyle style) {
        final GuiRenderState drawn = new GuiRenderState();
        final TextList lines = new TextList();
        lines.add("Style");
        HudRenderer.renderElement(
                client.font, new GuiGraphicsExtractor(client, drawn, 0, 0), lines, settings);
        final List<ScreenRectangle> texts = new ArrayList<>();
        drawn.forEachText(text -> texts.add(text.bounds()));
        final List<GuiElementRenderState> boxes = new ArrayList<>();
        drawn.forEachElement(boxes::add, GuiRenderState.TraverseRange.ALL);
        check(
                boxes.size() == (style == EnumTextStyle.BACKDROP ? 1 : 0),
                style + " must not draw " + boxes.size() + " boxes");
        final ScreenRectangle text = texts.getLast();
        final Font.PreparedText plain =
                client.font.prepareText(
                        Component.literal("Style").getVisualOrderText(),
                        text.left(),
                        text.top(),
                        0,
                        false,
                        false,
                        0);
        if (style == EnumTextStyle.OUTLINE) {
            check(
                    texts.size() == 2
                            && text.width() == plain.bounds().width()
                            && texts.getFirst().left() == text.left() - 1
                            && texts.getFirst().top() == text.top() - 1
                            && texts.getFirst().right() == text.right() + 1
                            && texts.getFirst().bottom() == text.bottom() + 1,
                    "The outline must reach one pixel around the text: " + texts);
        } else {
            check(
                    texts.size() == 1 && text.width() == plain.bounds().width() + 1,
                    style + " must draw the text once, with its shadow: " + texts);
        }
    }

    /** Compares where each line of text starts and ends. */
    private static void checkSides(
            final Minecraft client, final CoreSettings settings, final List<Integer> expected) {
        final NumberLines lines = new NumberLines(settings);
        lines.line("x").label("X: ").value("7");
        lines.line("bread").label("Bread: ").value("12");
        lines.line("heading").text(WIDE_HEADING);
        lines.line("list").text("List");
        final List<Integer> sides = new ArrayList<>();
        for (Component line : lines.build()) {
            final int lineStart =
                    HudRenderer.alignContentX(
                            settings, 0, client.font.width(WIDE_HEADING), client.font.width(line));
            final String text = line.getString();
            int width = lineStart;
            int start = -1;
            int end = 0;
            for (int i = 0; i < text.length(); i++) {
                final int spacing = text.charAt(i) - '\u2000';
                final boolean isSpacing = spacing >= 0 && spacing <= 8;
                if (!isSpacing && start < 0) {
                    start = width;
                }
                width += isSpacing ? 1 << spacing : client.font.width(text.substring(i, i + 1));
                if (!isSpacing) {
                    end = width;
                }
            }
            sides.add(start);
            sides.add(end);
        }
        check(
                sides.equals(expected),
                "%s must put the lines at %s, put them at %s"
                        .formatted(settings.elementOverrides.textAlignment, expected, sides));
    }

    private static TextList numberLines(final CoreSettings settings) {
        final NumberLines lines = new NumberLines(settings);
        lines.line("x").label("X: ").value("7.5", "000.0");
        lines.line("counts").label("Tea: ").value("3");
        lines.line("counts").label("Bread: ").value("12");
        lines.line("state").value("on");
        return lines.build();
    }

    private static List<String> numbers(final CoreSettings settings) {
        return numberLines(settings).stream()
                .map(line -> line.getString().replaceAll("[\u2000-\u2008]", ""))
                .toList();
    }

    private static List<Integer> lineWidths(final Minecraft client, final CoreSettings settings) {
        return numberLines(settings).subList(0, 3).stream().map(client.font::width).toList();
    }

    private static void editorLifecycle(final IDriver driver) {
        driver.onClient(
                client -> {
                    final int previous = client.options.menuBackgroundBlurriness().get();
                    try {
                        client.options.menuBackgroundBlurriness().set(7);
                        client.setScreenAndShow(new HudElementEditor());
                        check(
                                client.options.menuBackgroundBlurriness().get() == 0,
                                "Editor must disable blur while open");
                        client.setScreenAndShow(new HudElementEditor());
                        check(
                                client.options.menuBackgroundBlurriness().get() == 0,
                                "Replacing an editor must keep blur disabled");
                        client.setScreenAndShow(null);
                        check(
                                client.options.menuBackgroundBlurriness().get() == 7,
                                "Replacing the editor must restore the previous blur");
                    } finally {
                        client.setScreenAndShow(null);
                        client.options.menuBackgroundBlurriness().set(previous);
                    }
                });
        final int[] oldBounds = new int[2];
        driver.onClient(client -> client.setScreenAndShow(new HudElementEditor()));
        driver.waitTicks(4);
        driver.onClient(
                client -> {
                    final CoreSettings settings = TEXT.getElementConfig().getCoreSettings();
                    final ElementCorners bounds =
                            HudElementEditor.CORE_SETTINGS_ELEMENTS.get(settings.elementId).corners;
                    oldBounds[0] = bounds.left + 1;
                    oldBounds[1] = bounds.top + 1;
                    TEXT.empty = true;
                });
        driver.waitTicks(4);
        driver.onClient(
                client -> {
                    final HudElementEditor editor = (HudElementEditor) client.gui.screen();
                    final CoreSettings settings = TEXT.getElementConfig().getCoreSettings();
                    check(
                            editor.mouseInElement(oldBounds[0], oldBounds[1]) != settings.elementId,
                            "Empty text must not leave a selectable stale rectangle");
                    editor.closeWithoutSaving();
                    TEXT.empty = false;
                });
    }

    /** Links three elements with the mouse, puts one between two others, and takes one out. */
    private static void links(final IDriver driver) {
        final List<Boolean> wereEnabled = new ArrayList<>();
        final List<Probe> others = List.of(BEFORE_FIRST, BEFORE_SECOND, AFTER_FIRST, AFTER_SECOND);
        driver.onClient(
                client -> {
                    for (Probe probe : others) {
                        wereEnabled.add(settings(probe).enabled);
                        settings(probe).enabled = false;
                    }
                    settings(TEXT).enabled = false;
                    settings(PADDED).enabled = false;
                    LINKED.forEach(probe -> settings(probe).enabled = true);
                    client.setScreenAndShow(new HudElementEditor());
                });
        driver.waitTicks(4);
        // near the bottom of the first one, so that it snaps
        dragTo(driver, 1, 222, 43);
        driver.onClient(
                _ -> {
                    checkLink(1, "Linked first", EnumLinkSide.BELOW);
                    checkBox(0, 220, 20, 310, 40);
                    checkBox(1, 220, 40, 310, 70);
                });
        dragTo(driver, 2, 218, 72);
        driver.onClient(_ -> checkBox(2, 220, 70, 310, 90));
        driver.onClient(
                _ -> {
                    settings(LINKED.get(1)).enabled = false;
                });
        driver.waitTicks(2);
        driver.onClient(
                _ -> {
                    checkBox(0, 220, 20, 280, 40);
                    checkBox(2, 220, 40, 280, 60);
                    settings(LINKED.get(1)).enabled = true;
                });
        driver.waitTicks(2);
        // the first one moves all three
        dragTo(driver, 0, 200, 30);
        driver.onClient(
                _ -> {
                    checkBox(0, 200, 30, 290, 50);
                    checkBox(1, 200, 50, 290, 80);
                    checkBox(2, 200, 80, 290, 100);
                });
        // away from the stack, whose gap closes
        dragTo(driver, 1, 60, 150);
        driver.onClient(
                _ -> {
                    checkLink(1, "", EnumLinkSide.NONE);
                    checkLink(2, "Linked first", EnumLinkSide.BELOW);
                    checkBox(0, 200, 30, 260, 50);
                    checkBox(1, 60, 150, 150, 180);
                    checkBox(2, 200, 50, 260, 70);
                });
        // onto the edge between the other two
        dragTo(driver, 1, 201, 52);
        driver.onClient(
                _ -> {
                    checkLink(1, "Linked first", EnumLinkSide.BELOW);
                    checkLink(2, "Linked second", EnumLinkSide.BELOW);
                    checkBox(1, 200, 50, 290, 80);
                });
        dragTo(driver, 2, 60, 150);
        dragTo(driver, 2, 292, 31);
        driver.onClient(
                _ -> {
                    checkLink(2, "Linked first", EnumLinkSide.RIGHT);
                    checkBox(2, 290, 30, 340, 50);
                });
        driver.onClient(
                client -> {
                    ((HudElementEditor) client.gui.screen()).closeWithoutSaving();
                    for (int i = 0; i < LINKED.size(); i++) {
                        checkLink(i, "", EnumLinkSide.NONE);
                        settings(LINKED.get(i)).enabled = false;
                    }
                    for (int i = 0; i < others.size(); i++) {
                        settings(others.get(i)).enabled = wereEnabled.get(i);
                    }
                    settings(TEXT).enabled = true;
                    settings(PADDED).enabled = true;
                });
    }

    /** Drags the box of an element with the mouse, so that its corner ends at a place. */
    private static void dragTo(
            final IDriver driver, final int index, final int left, final int top) {
        final double[] grab = new double[4];
        driver.onClient(
                client -> {
                    final HudElementEditor editor = (HudElementEditor) client.gui.screen();
                    final ElementCorners corners = corners(settings(LINKED.get(index)));
                    grab[0] = corners.left + 3;
                    grab[1] = corners.top + 3;
                    grab[2] = left + 3;
                    grab[3] = top + 3;
                    editor.mouseClicked(mouse(grab[0], grab[1]), false);
                    // far away first: an element that starts at an edge has to leave it
                    editor.mouseDragged(mouse(grab[2] + 20, grab[3] + 20), 0, 0);
                });
        driver.waitTicks(2);
        driver.onClient(
                client -> {
                    final HudElementEditor editor = (HudElementEditor) client.gui.screen();
                    editor.mouseDragged(mouse(grab[2], grab[3]), 0, 0);
                });
        driver.waitTicks(2);
        driver.onClient(
                client ->
                        ((HudElementEditor) client.gui.screen())
                                .mouseReleased(mouse(grab[2], grab[3])));
        driver.waitTicks(2);
    }

    private static void checkLink(final int index, final String element, final EnumLinkSide side) {
        final CoreSettings settings = settings(LINKED.get(index));
        check(
                settings.link.element.equals(element) && settings.link.side == side,
                "%s must be %s \"%s\", is %s \"%s\""
                        .formatted(
                                settings.elementName,
                                side,
                                element,
                                settings.link.side,
                                settings.link.element));
    }

    private static void checkBox(
            final int index, final int left, final int top, final int right, final int bottom) {
        final CoreSettings settings = settings(LINKED.get(index));
        final ElementCorners corners = corners(settings);
        check(
                corners.left == left
                        && corners.top == top
                        && corners.right == right
                        && corners.bottom == bottom,
                "%s must be at %d,%d to %d,%d, is at %d,%d to %d,%d"
                        .formatted(
                                settings.elementName,
                                left,
                                top,
                                right,
                                bottom,
                                corners.left,
                                corners.top,
                                corners.right,
                                corners.bottom));
    }

    private static void editorReplacement(final IDriver driver) {
        final int[] savedX = new int[1];
        driver.onClient(
                client -> {
                    ConfigUtils.saveConfigClasses();
                    savedX[0] = BEFORE_FIRST.getElementConfig().getCoreSettings().x;
                    final CoreSettings other = BEFORE_SECOND.getElementConfig().getCoreSettings();
                    other.enabled = !other.enabled;
                    client.setScreenAndShow(new HudElementEditor());
                });
        driver.waitTicks(4);
        driver.onClient(
                client -> {
                    final CoreSettings other = BEFORE_SECOND.getElementConfig().getCoreSettings();
                    final boolean unsavedEnabled = other.enabled;
                    nudgeFirstElement((HudElementEditor) client.gui.screen());
                    client.setScreenAndShow(null);
                    check(
                            BEFORE_FIRST.getElementConfig().getCoreSettings().x == savedX[0],
                            "An editor that another screen replaces must undo its unsaved moves");
                    check(
                            BEFORE_SECOND.getElementConfig().getCoreSettings().enabled
                                    == unsavedEnabled,
                            "A replaced editor must keep other unsaved settings");
                    other.enabled = !unsavedEnabled;
                    client.setScreenAndShow(new HudElementEditor());
                });
        driver.waitTicks(4);
        driver.onClient(
                client -> {
                    final HudElementEditor editor = (HudElementEditor) client.gui.screen();
                    nudgeFirstElement(editor);
                    editor.mouseClicked(
                            mouse(editor.button2.getX() + 1, editor.button2.getY() + 1), false);
                    check(client.gui.screen() == null, "Save & Close must close the editor");
                    check(
                            BEFORE_FIRST.getElementConfig().getCoreSettings().x != savedX[0],
                            "Save & Close must keep the moves");
                    BEFORE_FIRST.getElementConfig().getCoreSettings().x = savedX[0];
                    ConfigUtils.saveConfigClasses();
                    client.setScreenAndShow(new HudElementEditor());
                });
        driver.waitTicks(4);
        driver.onClient(
                client -> {
                    final HudElementEditor editor = (HudElementEditor) client.gui.screen();
                    nudgeFirstElement(editor);
                    editor.keyPressed(new KeyEvent(InputConstants.KEY_ESCAPE, 0, 0));
                    client.setScreenAndShow(editor);
                });
        driver.waitTicks(4);
        driver.onClient(
                client -> {
                    final HudElementEditor editor = (HudElementEditor) client.gui.screen();
                    check(
                            editor.selectedElementIndex == CoreSettingsIdAssigner.INVALID_ID,
                            "An editor reopened after Undo must start without a selection");
                    editor.keyPressed(new KeyEvent(InputConstants.KEY_RIGHT, 0, 0));
                    editor.closeWithoutSaving();
                });
    }

    private static void nudgeFirstElement(final HudElementEditor editor) {
        final CoreSettings settings = BEFORE_FIRST.getElementConfig().getCoreSettings();
        final ElementCorners bounds =
                HudElementEditor.CORE_SETTINGS_ELEMENTS.get(settings.elementId).corners;
        final int oldX = settings.x;
        editor.mouseClicked(mouse(bounds.left + 1, bounds.top + 1), false);
        editor.keyPressed(new KeyEvent(InputConstants.KEY_RIGHT, 0, 0));
        check(settings.x != oldX, "The arrow key must move the clicked element");
    }

    private static void oversizedDrags(final IDriver driver) {
        driver.onClient(
                client -> {
                    ConfigUtils.saveConfigClasses();
                    client.setScreenAndShow(new HudElementEditor());
                });
        oversizedDrags(driver, PADDED);
        driver.onClient(client -> probeIgnoresPadding = true);
        oversizedDrags(driver, BEFORE_FIRST);
        driver.onClient(
                client -> {
                    probeWidth = PROBE_WIDTH;
                    probeHeight = PROBE_HEIGHT;
                    probeIgnoresPadding = false;
                    ((HudElementEditor) client.gui.screen()).closeWithoutSaving();
                });
    }

    private static void oversizedDrags(
            final IDriver driver, final ICoreHudElement<Settings> element) {
        for (EnumElementAnchor anchor : EnumElementAnchor.values()) {
            for (int overflow : new int[] {-3, -1, 0, 7}) {
                oversizedDrag(driver, element, anchor, overflow);
            }
        }
    }

    private static void oversizedDrag(
            final IDriver driver,
            final ICoreHudElement<Settings> element,
            final EnumElementAnchor anchor,
            final int overflow) {
        driver.onClient(
                client -> {
                    probeWidth = HudRenderer.getScaledWidth() + overflow;
                    probeHeight = HudRenderer.getScaledHeight() + overflow;
                    final CoreSettings settings = element.getElementConfig().getCoreSettings();
                    HudElementEditor.CORE_SETTINGS_ELEMENTS
                            .values()
                            .forEach(
                                    other ->
                                            other.coreSettings.enabled =
                                                    other.coreSettings == settings);
                    settings.elementAnchor = anchor;
                    settings.x = 0;
                    settings.y = 0;
                });
        driver.waitTicks(2);
        driver.onClient(
                client -> {
                    final HudElementEditor editor = (HudElementEditor) client.gui.screen();
                    final int x = editor.width / 2;
                    final int y = editor.height / 2;
                    moveMouse(client, x, y);
                    pressMouse(client, InputConstants.PRESS);
                    check(
                            editor.selectedElementIndex
                                    == element.getElementConfig().getCoreSettings().elementId,
                            "Clicking an element larger than the screen must select it");
                    moveMouse(client, x + 100, y + 100);
                    pressMouse(client, InputConstants.RELEASE);
                });
        driver.waitTicks(2);
        driver.onClient(
                client -> {
                    final CoreSettings settings = element.getElementConfig().getCoreSettings();
                    final ElementCorners bounds =
                            HudElementEditor.CORE_SETTINGS_ELEMENTS.get(settings.elementId).corners;
                    final int margin = ConfigUtils.getConfig().screenMargin;
                    final int right = HudRenderer.getScaledWidth() - margin;
                    final int bottom = HudRenderer.getScaledHeight() - margin;
                    check(
                            (bounds.left == margin || bounds.right == right)
                                    && (bounds.top == margin || bounds.bottom == bottom),
                            "An element larger than the screen must keep an edge on the margin: "
                                    + settings.elementName
                                    + ", "
                                    + anchor
                                    + ", overflow "
                                    + overflow
                                    + ", "
                                    + bounds.left
                                    + " "
                                    + bounds.top
                                    + " "
                                    + bounds.right
                                    + " "
                                    + bounds.bottom);
                });
    }

    private static void moveMouse(final Minecraft client, final int x, final int y) {
        final Window window = client.getWindow();
        final double windowX = (double) x * window.getScreenWidth() / window.getGuiScaledWidth();
        final double windowY = (double) y * window.getScreenHeight() / window.getGuiScaledHeight();
        client.mouseHandler.onMove(window.handle(), windowX, windowY, 0, 0);
        client.mouseHandler.handleAccumulatedMovement();
    }

    private static void pressMouse(final Minecraft client, final int action) {
        client.mouseHandler.onButton(
                client.getWindow().handle(),
                new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0),
                action);
    }

    private static void missingElementName(final IDriver driver) {
        driver.onClient(
                client -> {
                    ConfigUtils.saveConfigClasses();
                    final Path file =
                            client.gameDirectory
                                    .toPath()
                                    .resolve("config")
                                    .resolve(FIXTURE_CONFIG_NAME + ".json");
                    try {
                        final String saved = Files.readString(file);
                        final String nameless =
                                saved.replaceFirst("\"elementName\": \"First\",\\s*", "");
                        check(!nameless.equals(saved), "The config file must hold the name");
                        Files.writeString(file, nameless);
                        ConfigUtils.loadConfigClasses();
                        check(
                                "First"
                                        .equals(
                                                BEFORE_FIRST
                                                        .getElementConfig()
                                                        .getCoreSettings()
                                                        .elementName),
                                "An element saved without a name must load its default name");
                        Files.writeString(file, saved);
                        ConfigUtils.loadConfigClasses();
                    } catch (IOException exception) {
                        throw new UncheckedIOException(exception);
                    }
                });
    }

    private static void anchorCycles(final IDriver driver) {
        driver.onClient(client -> client.setScreenAndShow(new HudElementEditor()));
        for (ICoreHudElement<Settings> element :
                List.<ICoreHudElement<Settings>>of(TEXT, BEFORE_FIRST, PADDED)) {
            for (int padding : new int[] {0, 2, 6}) {
                driver.onClient(
                        client -> {
                            final CoreSettings settings =
                                    element.getElementConfig().getCoreSettings();
                            settings.elementAnchor = EnumElementAnchor.TOP_LEFT;
                            settings.x = 20;
                            settings.y = 24;
                            settings.elementOverrides.padding.enabled = true;
                            settings.elementOverrides.padding.value = padding;
                        });
                driver.waitTicks(4);
                for (int i = 0; i < EnumElementAnchor.values().length; i++) {
                    final int[] previous = new int[2];
                    driver.onClient(
                            client -> {
                                final CoreSettings settings =
                                        element.getElementConfig().getCoreSettings();
                                final ElementCorners bounds =
                                        HudElementEditor.CORE_SETTINGS_ELEMENTS.get(
                                                        settings.elementId)
                                                .corners;
                                previous[0] = bounds.left;
                                previous[1] = bounds.top;
                                final HudElementEditor editor =
                                        (HudElementEditor) client.gui.screen();
                                editor.selectedElementIndex = settings.elementId;
                                editor.keyPressed(new KeyEvent(InputConstants.KEY_SPACE, 0, 0));
                            });
                    driver.waitTicks(3);
                    driver.onClient(
                            client -> {
                                final CoreSettings settings =
                                        element.getElementConfig().getCoreSettings();
                                final ElementCorners bounds =
                                        HudElementEditor.CORE_SETTINGS_ELEMENTS.get(
                                                        settings.elementId)
                                                .corners;
                                check(
                                        bounds.left == previous[0] && bounds.top == previous[1],
                                        "Anchor cycling moved "
                                                + element.getClass().getSimpleName()
                                                + " with padding "
                                                + padding
                                                + " at "
                                                + settings.elementAnchor);
                            });
                }
            }
        }
        driver.onClient(client -> ((HudElementEditor) client.gui.screen()).closeWithoutSaving());
    }

    private static void statusEffects(final IDriver driver) {
        driver.onClient(
                client -> {
                    final var config = ConfigUtils.getConfig();
                    final boolean show = config.showVanillaStatusEffects;
                    try {
                        config.showVanillaStatusEffects = true;
                        HIDE_EFFECTS[0] = true;
                        check(
                                HudRendererLib.shouldHideVanillaStatusEffects(),
                                "A registered hider must hide vanilla status effects");
                        HIDE_EFFECTS[0] = false;
                        config.showVanillaStatusEffects = false;
                        check(
                                HudRendererLib.shouldHideVanillaStatusEffects(),
                                "Global toggle must hide vanilla status effects");
                    } finally {
                        HIDE_EFFECTS[0] = false;
                        config.showVanillaStatusEffects = show;
                    }
                });
    }

    /** The top right pair of elements, and what the game draws there. */
    private static void vanillaHud(final IDriver driver) {
        driver.onClient(_ -> placeInCorner());
        assertPlaces(driver, "no vanilla HUD", 0, 0);
        toastPlacement(driver);

        driver.onClient(client -> addEffects(client, MobEffects.SPEED, MobEffects.LUCK));
        assertPlaces(driver, "a row of effects", 0, EFFECT_ROW_BOTTOM);
        driver.onClient(client -> addEffects(client, MobEffects.POISON));
        // beside the only harmful effect is nearer than below it
        assertPlaces(driver, "two rows of effects", -EFFECT_WIDTH, EFFECT_ROW_BOTTOM);

        driver.onClient(_ -> HIDE_EFFECTS[0] = true);
        assertPlaces(driver, "hidden effects", 0, 0);
        driver.onClient(
                _ -> {
                    HIDE_EFFECTS[0] = false;
                    ConfigUtils.getConfig().avoidVanillaHud = false;
                });
        assertPlaces(driver, "Avoid Vanilla HUD off", 0, 0);
        driver.onClient(
                client -> {
                    ConfigUtils.getConfig().avoidVanillaHud = true;
                    client.setScreenAndShow(new HudElementEditor());
                });
        assertPlaces(driver, "the editor", 0, 0);
        driver.onClient(
                client -> {
                    ((HudElementEditor) client.gui.screen()).closeWithoutSaving();
                    client.player.removeEffect(MobEffects.SPEED);
                    client.player.removeEffect(MobEffects.LUCK);
                    client.player.removeEffect(MobEffects.POISON);
                    // the editor went back to the saved places
                    placeInCorner();
                });
        assertPlaces(driver, "no effects again", 0, 0);

        final List<BossEvent> bosses = new ArrayList<>();
        driver.onClient(
                _ -> {
                    final CoreSettings text = TEXT.getElementConfig().getCoreSettings();
                    text.elementAnchor = EnumElementAnchor.TOP;
                    text.x = 0;
                });
        driver.onClient(client -> addBoss(client, bosses));
        assertPlaces(driver, "one boss bar", 0, BOSS_BAR_BOTTOM);
        driver.onClient(client -> addBoss(client, bosses));
        assertPlaces(driver, "two boss bars", 0, BOSS_BAR_BOTTOM + BOSS_BAR_HEIGHT);
        driver.onClient(
                client -> {
                    // the long text would reach the crosshair
                    TEXT.isShort = true;
                    addBoss(client, bosses);
                    addBoss(client, bosses);
                });
        assertPlaces(driver, "four boss bars", 0, BOSS_BAR_BOTTOM + 3 * BOSS_BAR_HEIGHT);
        driver.onClient(_ -> TEXT.isShort = false);
        driver.onClient(
                client -> {
                    removeBosses(client, bosses);
                    final CoreSettings text = TEXT.getElementConfig().getCoreSettings();
                    text.elementAnchor = EnumElementAnchor.TOP_RIGHT;
                    text.x = -5;
                    // beside the scoreboard and still clear of the crosshair
                    text.elementOverrides.maxWidth = new IntegerOverride(true, NARROW_WIDTH);
                    // beside the scoreboard's middle, and above the hearts
                    text.y = HudRenderer.getScaledHeight() / 2 - 30;
                    PADDED.getElementConfig().getCoreSettings().y = 5;
                    showScoreboard(client);
                });
        // one unit of the screen is free on the right of the scoreboard's background
        final int[] scoreboard = new int[1];
        driver.onClient(
                client -> scoreboard[0] = client.font.width(WIDEST_SCORE) + SCOREBOARD_PADDING);
        assertPlaces(driver, "a scoreboard", -scoreboard[0], 0);
        blockAtBottom(driver);
        driver.onClient(HudClientScenarios::removeScoreboard);
        assertPlaces(driver, "no scoreboard", 0, 0);
        driver.onClient(
                _ ->
                        TEXT.getElementConfig()
                                        .getCoreSettings()
                                        .elementOverrides
                                        .maxWidth
                                        .enabled =
                                false);
        everythingAtOnce(driver);
        subtitles(driver);
        hotbar(driver);
    }

    /** Effects, boss bars and a scoreboard at once: both elements keep the margin to all. */
    private static void everythingAtOnce(final IDriver driver) {
        final List<BossEvent> bosses = new ArrayList<>();
        driver.onClient(
                client -> {
                    placeInCorner();
                    addEffects(client, MobEffects.SPEED, MobEffects.POISON);
                    addBoss(client, bosses);
                    addBoss(client, bosses);
                    showScoreboard(client);
                });
        driver.waitTicks(3);
        driver.onClient(
                client -> {
                    final List<ElementCorners> drawn = new ArrayList<>();
                    VanillaHud.collectDrawn(drawn);
                    // two rows of effects, the bars, the scoreboard and the hotbar
                    check(drawn.size() == 5, "The game must draw five parts, drew " + drawn.size());
                    for (CoreSettings settings :
                            List.of(
                                    TEXT.getElementConfig().getCoreSettings(),
                                    PADDED.getElementConfig().getCoreSettings())) {
                        final ElementCorners own = corners(settings);
                        check(!settings.hasNoRoom, settings.elementName + " must have a place");
                        for (ElementCorners other : drawn) {
                            check(
                                    isApart(own, other),
                                    settings.elementName + " is closer than the margin");
                        }
                    }
                    removeBosses(client, bosses);
                    client.player.removeEffect(MobEffects.SPEED);
                    client.player.removeEffect(MobEffects.POISON);
                    removeScoreboard(client);
                });
        assertPlaces(driver, "nothing after everything", 0, 0);
    }

    private static void playSounds(final Minecraft client, final SoundEvent... sounds) {
        for (SoundEvent sound : sounds) {
            client.level.playLocalSound(client.player, sound, SoundSource.NEUTRAL, 1.0F, 1.0F);
        }
    }

    /** Null without subtitles. The hotbar is always drawn, and comes after them. */
    private static @Nullable ElementCorners subtitlesPlace() {
        final List<ElementCorners> drawn = new ArrayList<>();
        VanillaHud.collectDrawn(drawn);
        return drawn.size() < 2 ? null : drawn.getFirst();
    }

    /** Elements at the bottom right make room for subtitles, and keep still while they change. */
    private static void subtitles(final IDriver driver) {
        final CoreSettings text = TEXT.getElementConfig().getCoreSettings();
        final CoreSettings padded = PADDED.getElementConfig().getCoreSettings();
        driver.onClient(
                client -> {
                    for (CoreSettings settings : List.of(text, padded)) {
                        settings.elementAnchor = EnumElementAnchor.BOTTOM_RIGHT;
                        settings.x = -5;
                    }
                    TEXT.isShort = true;
                    text.y = -5;
                    padded.y = -45;
                    client.options.showSubtitles().set(true);
                });
        driver.waitTicks(3);
        final ElementCorners[] before = new ElementCorners[2];
        driver.onClient(
                client -> {
                    before[0] = corners(text);
                    before[1] = corners(padded);
                    playSounds(
                            client,
                            SoundEvents.BAT_AMBIENT,
                            SoundEvents.ENDERMAN_AMBIENT,
                            SoundEvents.GENERIC_EXPLODE.value());
                });
        driver.waitTicks(5);
        final int[] shift = new int[2];
        driver.onClient(
                _ -> {
                    final List<ElementCorners> drawn = new ArrayList<>();
                    VanillaHud.collectDrawn(drawn);
                    check(drawn.size() == 2, "The game must draw subtitles and the hotbar");
                    for (CoreSettings settings : List.of(text, padded)) {
                        check(!settings.hasNoRoom, settings.elementName + " must have a place");
                        for (ElementCorners other : drawn) {
                            check(
                                    isApart(corners(settings), other),
                                    settings.elementName + " lies under the subtitles");
                        }
                    }
                    shift[0] = padded.shiftX;
                    shift[1] = padded.shiftY;
                });
        for (int tick = 0; tick < SUBTITLE_TICKS; tick += SUBTITLE_STEP) {
            // after the longer lines are gone, this short one is left
            if (tick == SHORT_SUBTITLE_TICK) {
                driver.onClient(
                        client -> {
                            // on a stalled computer they are gone already, by real time
                            if (subtitlesPlace() != null) {
                                playSounds(client, SoundEvents.BAT_AMBIENT);
                            }
                        });
            }
            driver.waitTicks(SUBTITLE_STEP);
            driver.onClient(
                    _ -> {
                        final boolean isShown = subtitlesPlace() != null;
                        check(
                                padded.shiftX == (isShown ? shift[0] : 0)
                                        && padded.shiftY == (isShown ? shift[1] : 0),
                                "Elements must keep still until the last subtitle is gone");
                    });
        }
        driver.onClient(client -> playSounds(client, SoundEvents.ENDERMAN_AMBIENT));
        driver.waitTicks(3);
        final int[] size = new int[2];
        driver.onClient(
                client -> {
                    size[0] = subtitlesPlace().right - subtitlesPlace().left;
                    size[1] = client.options.guiScale().get();
                    client.options.guiScale().set(client.getWindow().getGuiScale() == 1 ? 2 : 1);
                    client.resizeGui();
                });
        driver.waitTicks(3);
        driver.onClient(
                client -> {
                    check(
                            subtitlesPlace().right - subtitlesPlace().left == size[0],
                            "The place of the subtitles must follow the size of the screen");
                    client.options.guiScale().set(size[1]);
                    client.resizeGui();
                });
        driver.waitTicks(SUBTITLE_TICKS);
        driver.onClient(
                client -> {
                    check(
                            corners(text).top == before[0].top
                                    && corners(padded).left == before[1].left,
                            "Elements must go back when the subtitles are gone");
                    client.options.showSubtitles().set(false);
                    TEXT.isShort = false;
                    placeInCorner();
                });
        assertPlaces(driver, "no subtitles", 0, 0);
    }

    /** An element just clear of the hotbar makes room for what comes beside it. */
    private static void hotbar(final IDriver driver) {
        final CoreSettings settings = PADDED.getElementConfig().getCoreSettings();
        final CoreSettings text = TEXT.getElementConfig().getCoreSettings();
        driver.onClient(
                _ -> {
                    text.enabled = false;
                    settings.elementAnchor = EnumElementAnchor.BOTTOM_LEFT;
                    settings.x = 0;
                    settings.y = 0;
                });
        driver.waitTicks(3);
        driver.onClient(
                _ ->
                        settings.x =
                                HudRenderer.getScaledWidth() / 2
                                        + HOTBAR_SIDE
                                        - corners(settings).left);
        assertBesideHotbar(driver, "the hotbar alone", false);
        driver.onClient(
                _ -> {
                    settings.elementAnchor = EnumElementAnchor.CENTER;
                    settings.x = 0;
                    settings.y = HudRenderer.getScaledHeight() / 2 - 20;
                });
        assertBesideHotbar(driver, "the Center anchor on the hotbar", true);
        driver.onClient(_ -> settings.y = 20);
        assertBesideHotbar(driver, "the Center anchor below the crosshair", false);
        driver.onClient(
                _ -> {
                    settings.elementAnchor = EnumElementAnchor.BOTTOM_LEFT;
                    settings.x = 0;
                    settings.y = 0;
                });
        driver.waitTicks(3);
        driver.onClient(
                _ ->
                        settings.x =
                                HudRenderer.getScaledWidth() / 2
                                        + HOTBAR_SIDE
                                        - corners(settings).left);
        driver.onClient(
                client -> {
                    // film-setting: the indicator takes room, and this scenario is never filmed
                    client.options.attackIndicator().set(AttackIndicatorStatus.HOTBAR);
                });
        assertBesideHotbar(driver, "the attack indicator", true);
        driver.onClient(
                client -> {
                    // film-setting: back to the default, and this scenario is never filmed
                    client.options.attackIndicator().set(AttackIndicatorStatus.CROSSHAIR);
                });
        assertBesideHotbar(driver, "no attack indicator", false);
        driver.onClient(
                client -> {
                    client.options.mainHand().set(HumanoidArm.LEFT);
                    client.player.setMainArm(HumanoidArm.LEFT);
                    client.player.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
                });
        assertBesideHotbar(driver, "the off-hand slot", true);
        driver.onClient(
                client -> {
                    client.options.mainHand().set(HumanoidArm.RIGHT);
                    client.player.setMainArm(HumanoidArm.RIGHT);
                    client.player.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
                    text.enabled = true;
                });
    }

    private static void assertBesideHotbar(
            final IDriver driver, final String what, final boolean isMoved) {
        driver.waitTicks(3);
        driver.onClient(
                _ -> {
                    final CoreSettings settings = PADDED.getElementConfig().getCoreSettings();
                    final List<ElementCorners> drawn = new ArrayList<>();
                    VanillaHud.collectDrawn(drawn);
                    check(
                            (settings.shiftX != 0 || settings.shiftY != 0) == isMoved
                                    && drawn.size() == 1
                                    && isApart(corners(settings), drawn.getFirst()),
                            "With %s the element moved by %d, %d"
                                    .formatted(what, settings.shiftX, settings.shiftY));
                });
    }

    private static boolean isApart(final ElementCorners own, final ElementCorners other) {
        return own.right <= other.left
                || other.right <= own.left
                || own.bottom <= other.top
                || other.bottom <= own.top;
    }

    private static void removeBosses(final Minecraft client, final List<BossEvent> bosses) {
        for (BossEvent boss : bosses) {
            client.gui
                    .hud
                    .getBossOverlay()
                    .update(ClientboundBossEventPacket.createRemovePacket(boss.getId()));
        }
    }

    private static void removeScoreboard(final Minecraft client) {
        final var scores = client.level.getScoreboard();
        scores.removeObjective(scores.getObjective(OBJECTIVE));
    }

    /**
     * Under the scoreboard there is room for the lower element of a block, and for both only once
     * the upper one is short.
     */
    private static void blockAtBottom(final IDriver driver) {
        final CoreSettings upper = TEXT.getElementConfig().getCoreSettings();
        final CoreSettings lower = PADDED.getElementConfig().getCoreSettings();
        final int[] places = {upper.x, upper.y, lower.x, lower.y};
        driver.onClient(
                _ -> {
                    ConfigUtils.getConfig().avoidVanillaHud = false;
                    upper.elementAnchor = EnumElementAnchor.BOTTOM_RIGHT;
                    lower.elementAnchor = EnumElementAnchor.BOTTOM_RIGHT;
                });
        driver.waitTicks(3);
        driver.onClient(
                _ -> {
                    final int top =
                            HudRenderer.getScaledHeight() / 2
                                    + SCOREBOARD_LOWER_PART
                                    + SHORT_HEIGHT;
                    lower.y += top - corners(lower).top;
                    upper.y += top - corners(upper).bottom;
                    ConfigUtils.getConfig().avoidVanillaHud = true;
                });
        driver.waitTicks(3);
        driver.onClient(
                _ -> {
                    check(
                            upper.hasNoRoom && !lower.hasNoRoom,
                            "The scoreboard must take the room of the upper element only");
                    check(
                            lower.shiftX == 0 && lower.shiftY == 0,
                            "The lower element must stay when the upper one is left out");
                    TEXT.isShort = true;
                });
        driver.waitTicks(3);
        driver.onClient(
                _ -> {
                    check(!upper.hasNoRoom, "A short upper element must come back by itself");
                    TEXT.isShort = false;
                    upper.elementAnchor = EnumElementAnchor.TOP_RIGHT;
                    lower.elementAnchor = EnumElementAnchor.TOP_RIGHT;
                    upper.x = places[0];
                    upper.y = places[1];
                    lower.x = places[2];
                    lower.y = places[3];
                });
    }

    private static void toastPlacement(final IDriver driver) {
        final HudRendererLibConfig original = ConfigUtils.getConfig();
        final List<ToastProbe> toasts = new ArrayList<>();
        driver.onClient(
                client -> {
                    toasts.add(new ToastProbe(client.font));
                    toasts.add(new ToastProbe(client.font));
                    client.gui.toastManager().addToast(toasts.getFirst());
                });
        final ToastProbe first = toasts.getFirst();
        final ToastProbe second = toasts.getLast();
        assertPlaces(driver, "one toast", 0, first.height());
        driver.onClient(client -> client.gui.toastManager().addToast(second));
        assertPlaces(driver, "two toasts", 0, first.height() + second.height());
        driver.onClient(
                _ -> {
                    check(
                            first.top == 0 && second.top == first.height(),
                            "Toasts must stay at the top");
                    final String saved = "{\"toastAvoidance\":\"MOVE_TOASTS\"}";
                    final HudRendererLibConfig loaded =
                            new Gson().fromJson(saved, HudRendererLibConfig.class);
                    AutoConfig.getConfigHolder(HudRendererLibConfig.class).setConfig(loaded);
                });
        assertPlaces(driver, "Move Toasts", 0, 0);
        driver.onClient(
                _ -> {
                    final HudRendererLibConfig config = ConfigUtils.getConfig();
                    final ElementCorners lower =
                            corners(PADDED.getElementConfig().getCoreSettings());
                    check(
                            first.top == lower.bottom + config.screenMargin
                                    && second.top == first.top + first.height(),
                            "Toasts must stack below the lower HUD element");
                    TEXT.getElementConfig().getCoreSettings().enabled = false;
                    final CoreSettings padded = PADDED.getElementConfig().getCoreSettings();
                    padded.elementAnchor = EnumElementAnchor.TOP_LEFT;
                    padded.x = lower.left;
                });
        driver.waitTicks(3);
        driver.onClient(
                _ -> {
                    final CoreSettings padded = PADDED.getElementConfig().getCoreSettings();
                    final int margin = ConfigUtils.getConfig().screenMargin;
                    check(
                            first.top == corners(padded).bottom + margin,
                            "Toasts must avoid a panel dragged from the left");
                    padded.y += HudRenderer.getScaledHeight() - margin - corners(padded).bottom;
                });
        driver.waitTicks(3);
        driver.onClient(
                _ -> {
                    check(
                            first.top == 0
                                    && second.top + second.height() <= HudRenderer.getScaledHeight()
                                    && second.top == first.top + first.height(),
                            "A low HUD must not push the toast stack off screen");
                    PADDED.getElementConfig().getCoreSettings().enabled = false;
                });
        driver.waitTicks(3);
        driver.onClient(
                _ -> {
                    check(first.top == 0, "Toasts moved without a top-right HUD");
                    placeInCorner();
                    ConfigUtils.getConfig().avoidVanillaHud = false;
                });
        assertPlaces(driver, "toast avoidance off", 0, 0);
        driver.onClient(
                client -> {
                    check(
                            first.top == 0 && second.top == first.height(),
                            "Disabled avoidance moved toasts");
                    client.gui.toastManager().clear();
                    AutoConfig.getConfigHolder(HudRendererLibConfig.class).setConfig(original);
                });
    }

    private static final class ToastProbe extends TutorialToast {
        private float top = Float.NaN;

        private ToastProbe(final Font font) {
            super(font, Icons.TREE, Component.literal("Toast"), null, false);
        }

        @Override
        public void extractRenderState(
                final GuiGraphicsExtractor graphics,
                final Font font,
                final long fullyVisibleForMs) {
            this.top = graphics.pose().m21();
            super.extractRenderState(graphics, font, fullyVisibleForMs);
        }
    }

    private static void placeInCorner() {
        place(TEXT.getElementConfig().getCoreSettings(), -5, 5);
        place(PADDED.getElementConfig().getCoreSettings(), -5, 45);
    }

    private static void place(final CoreSettings settings, final int x, final int y) {
        settings.enabled = true;
        settings.elementAnchor = EnumElementAnchor.TOP_RIGHT;
        settings.x = x;
        settings.y = y;
    }

    /**
     * Checks how far the text element is moved, which starts the margin away from the edge and ends
     * the margin away from what the game draws, and that the one under it is still clear of it.
     */
    private static void assertPlaces(
            final IDriver driver, final String what, final int shiftX, final int shiftY) {
        driver.waitTicks(3);
        driver.onClient(
                _ -> {
                    final CoreSettings text = TEXT.getElementConfig().getCoreSettings();
                    final CoreSettings padded = PADDED.getElementConfig().getCoreSettings();
                    final ElementCorners top = corners(text);
                    final ElementCorners bottom = corners(padded);
                    check(
                            text.shiftX == shiftX && text.shiftY == shiftY,
                            "With %s the element must move by %d, %d, moved by %d, %d"
                                    .formatted(what, shiftX, shiftY, text.shiftX, text.shiftY));
                    check(
                            top.right <= bottom.left
                                    || bottom.right <= top.left
                                    || top.bottom <= bottom.top
                                    || bottom.bottom <= top.top,
                            "With " + what + " the elements must stay apart");
                    check(
                            shiftX != 0 || shiftY != 0 || padded.shiftX == 0 && padded.shiftY == 0,
                            "With " + what + " nothing may move");
                });
    }

    private static ElementCorners corners(final CoreSettings settings) {
        return HudElementEditor.CORE_SETTINGS_ELEMENTS.get(settings.elementId).corners;
    }

    @SafeVarargs
    private static void addEffects(final Minecraft client, final Holder<MobEffect>... effects) {
        for (Holder<MobEffect> effect : effects) {
            client.player.addEffect(
                    new MobEffectInstance(effect, EFFECT_TICKS, 0, false, false, true));
        }
    }

    private static void addBoss(final Minecraft client, final List<BossEvent> bosses) {
        final BossEvent boss =
                new LerpingBossEvent(
                        UUID.randomUUID(),
                        Component.literal("Boss"),
                        1,
                        BossEvent.BossBarColor.PINK,
                        BossEvent.BossBarOverlay.PROGRESS,
                        false,
                        false,
                        false);
        bosses.add(boss);
        client.gui.hud.getBossOverlay().update(ClientboundBossEventPacket.createAddPacket(boss));
    }

    private static void showScoreboard(final Minecraft client) {
        final var scores = client.level.getScoreboard();
        final Objective objective =
                scores.addObjective(
                        OBJECTIVE,
                        ObjectiveCriteria.DUMMY,
                        Component.literal("Scores"),
                        ObjectiveCriteria.RenderType.INTEGER,
                        false,
                        null);
        for (int i = 0; i < 15; i++) {
            scores.getOrCreatePlayerScore(
                            ScoreHolder.forNameOnly("Player " + (char) ('A' + i)), objective)
                    .set(100);
        }
        scores.setDisplayObjective(DisplaySlot.SIDEBAR, objective);
    }

    private static void assertRendering(
            final IDriver driver, final Probe probe, final String message) {
        final int[] before = new int[1];
        driver.onClient(client -> before[0] = probe.renders);
        driver.waitTicks(5);
        driver.onClient(client -> check(probe.renders > before[0], message));
    }

    private static void check(final boolean condition, final String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    @Config(name = FIXTURE_CONFIG_NAME)
    public static final class FixtureConfig implements ConfigData {
        public Settings first = new Settings("First", 16, 18);
        public Settings second = new Settings("Second", 16, 42);
        public Settings third = new Settings("Third", 16, 66);
        public Settings fourth = new Settings("Fourth", 16, 90);
        public Settings text = new Settings("Text", 130, 18);
        public Settings padded = new Settings("Padded custom", 16, 116);
        public Settings linkedFirst = new Settings("Linked first", 220, 20, false);
        public Settings linkedSecond = new Settings("Linked second", 220, 90, false);
        public Settings linkedThird = new Settings("Linked third", 220, 150, false);
    }

    public static final class Settings implements ICoreSettingsContainer {
        private CoreSettings coreSettings;

        public Settings(final String name, final int x, final int y) {
            this(name, x, y, true);
        }

        public Settings(final String name, final int x, final int y, final boolean enabled) {
            this.coreSettings = new CoreSettings(name, enabled, x, y, EnumElementAnchor.TOP_LEFT);
        }

        @Override
        public CoreSettings getCoreSettings() {
            return this.coreSettings;
        }

        @Override
        public void setCoreSettings(final CoreSettings settings) {
            this.coreSettings = settings;
        }
    }

    private static final class TextProbe implements IBasicCoreHudElement<Settings> {
        private boolean empty;
        private boolean isShort;

        @Override
        public Settings getElementConfig() {
            return AutoConfig.getConfigHolder(FixtureConfig.class).getConfig().text;
        }

        @Override
        public TextList getLines() {
            final TextList lines = new TextList();
            if (this.empty) {
                return lines;
            }
            if (this.isShort) {
                lines.add("Short");
                return lines;
            }
            lines.add("A long HUD line wraps into several short lines");
            lines.addEmpty();
            return lines;
        }
    }

    /** A custom element that can be linked. */
    private record LinkedProbe(Function<FixtureConfig, Settings> config, int width, int height)
            implements ICoreHudElement<Settings> {
        @Override
        public Settings getElementConfig() {
            return this.config.apply(AutoConfig.getConfigHolder(FixtureConfig.class).getConfig());
        }

        @Override
        public void render(final GuiGraphicsExtractor graphics, final DeltaTracker deltaTracker) {
            final CoreSettings settings = settings(this);
            HudRenderer.renderBackdrop(
                    graphics, HudRenderer.place(settings, this.width, this.height), settings);
        }
    }

    private static CoreSettings settings(final ICoreHudElement<Settings> element) {
        return element.getElementConfig().getCoreSettings();
    }

    private static final class PaddedProbe implements ICoreHudElement<Settings> {
        @Override
        public boolean listsNamesAndValues() {
            return true;
        }

        @Override
        public Settings getElementConfig() {
            return AutoConfig.getConfigHolder(FixtureConfig.class).getConfig().padded;
        }

        @Override
        public void render(final GuiGraphicsExtractor graphics, final DeltaTracker deltaTracker) {
            final CoreSettings settings = this.getElementConfig().getCoreSettings();
            final int padding = HudRendererLib.getPadding(settings);
            final int x = HudRenderer.getPosX(settings, probeWidth);
            int y = HudRenderer.getPosY(settings, probeHeight);
            switch (settings.elementAnchor) {
                case BOTTOM_LEFT, BOTTOM, BOTTOM_RIGHT -> y -= padding * 2;
                case LEFT, CENTER, RIGHT -> y -= padding;
            }
            final ElementCorners bounds =
                    HudRenderer.getCornersWithPadding(
                            x, y, x + probeWidth, y + probeHeight, settings);
            bounds.bottom += padding * 2;
            HudRenderer.setElementBounds(settings, bounds);
            graphics.fill(bounds.left, bounds.top, bounds.right, bounds.bottom, 0x80000000);
        }
    }

    private static final class Probe implements ICoreHudElement<Settings> {
        private final String label;
        private final boolean before;
        private final int index;
        private int renders;

        private Probe(final String label, final boolean before, final int index) {
            this.label = label;
            this.before = before;
            this.index = index;
        }

        @Override
        public Settings getElementConfig() {
            final FixtureConfig config =
                    AutoConfig.getConfigHolder(FixtureConfig.class).getConfig();
            return switch (this.index) {
                case 0 -> config.first;
                case 1 -> config.second;
                case 2 -> config.third;
                default -> config.fourth;
            };
        }

        @Override
        public LayerInfo getLayerInfo() {
            return new LayerInfo(EnumVanillaHudLayer.CHAT, this.before);
        }

        @Override
        public void render(final GuiGraphicsExtractor graphics, final DeltaTracker deltaTracker) {
            this.renders++;
            if (collectOrder) {
                ORDER.add(this.label);
            }
            final CoreSettings settings = this.getElementConfig().getCoreSettings();
            final int x =
                    probeIgnoresPadding
                            ? settings.x
                                    + HudRenderer.getXOffsetNoPadding(
                                            settings.elementAnchor, probeWidth)
                            : HudRenderer.getPosX(settings, probeWidth);
            final int y =
                    probeIgnoresPadding
                            ? settings.y
                                    + HudRenderer.getYOffsetNoPadding(
                                            settings.elementAnchor, probeHeight)
                            : HudRenderer.getPosY(settings, probeHeight);
            HudRenderer.setElementBounds(settings, x, y, x + probeWidth, y + probeHeight);
            graphics.fill(x, y, x + probeWidth, y + probeHeight, 0x80000000);
            graphics.text(Minecraft.getInstance().font, this.label, x + 2, y + 2, 0xFFFFFFFF);
        }
    }

    @Config(name = "hudrendererlib-unrepaired-fixture")
    public static final class UnrepairedConfig implements ConfigData {
        private final Pattern hidden = Pattern.compile("");
        private Settings hud;
    }

    private static final class UnrepairedSerializer implements ConfigSerializer<UnrepairedConfig> {
        @Override
        public void serialize(final UnrepairedConfig config) {}

        @Override
        public UnrepairedConfig deserialize() {
            return new UnrepairedConfig();
        }

        @Override
        public UnrepairedConfig createDefault() {
            return new UnrepairedConfig();
        }
    }
}
