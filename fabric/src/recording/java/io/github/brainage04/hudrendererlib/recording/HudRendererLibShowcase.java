package io.github.brainage04.hudrendererlib.recording;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.brainage04.hudrendererlib.HudRendererLib;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.ElementCorners;
import io.github.brainage04.hudrendererlib.config.core.EnumLinkSide;
import io.github.brainage04.hudrendererlib.config.core.EnumTextStyle;
import io.github.brainage04.hudrendererlib.hud.core.HudElementEditor;
import io.github.brainage04.hudrendererlib.hud.core.IBasicCoreHudElement;
import io.github.brainage04.hudrendererlib.keys.ModKeys;
import io.github.brainage04.hudrendererlib.util.ConfigUtils;
import io.github.brainage04.minecraftmodconventions.ClientGameTestCommands;
import io.github.brainage04.minecraftmodconventions.ClientGameTestMouse;
import io.github.brainage04.minecraftmodconventions.ClientGameTestPlayerActions;
import io.github.brainage04.minecraftmodconventions.ClientGameTestRecorder;
import io.github.brainage04.minecraftmodconventions.ClientGameTestServers;
import io.github.brainage04.minecraftmodconventions.ClientGameTestStages;
import io.github.brainage04.minecraftmodconventions.ClientGameTestWaits;
import io.github.brainage04.minecraftmodconventions.InputOverlay;
import io.github.brainage04.minecraftmodconventions.PerformanceOverlayPlacement;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Options;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;

/**
 * Films what the library adds to a mod's HUD. The element editor stands in front of grass, and the
 * other scenes in front of snow, where light text is hard to read.
 */
@SuppressWarnings("UnstableApiUsage") // Fabric marks its client GameTest API experimental
public final class HudRendererLibShowcase {
    private static final Identifier FRAME_COUNTER =
            Identifier.fromNamespaceAndPath("hudrendererlib", "film_frame_counter");

    /**
     * The grass of the flat world (FlatLevelGeneratorSettings.java:215-217 in 26.3). The scenery
     * has its places in numbers, so buildScenery checks this one.
     */
    private static final int GROUND = -61;

    private static final Vec3 STAND = new Vec3(0.5D, GROUND + 1, 7.5D);

    private static final int SNOW_FROM_Z = 7;
    private static final float DOWN = 22.0F;
    private static final float TO_THE_SNOW = 0.0F;
    private static final float TO_THE_GRASS = 180.0F;
    private static final int TOOL_NAME_TICKS = 40;
    private static final int SNOW_CHUNKS = 5;

    private static final List<String> SCENERY =
            List.of(
                    // film-setting: the light stays the same through the film
                    "gamerule advance_time false",
                    // film-setting: no rain over the captions
                    "gamerule advance_weather false",
                    "gamerule spawn_mobs false",
                    "gamerule show_advancement_messages false",
                    // film-setting: set once, before the player joins
                    "time set noon",
                    "place template minecraft:igloo/top -3 -60 37",
                    "place feature minecraft:spruce -14 -60 22",
                    "place feature minecraft:spruce -20 -60 29",
                    "place feature minecraft:spruce -12 -60 38",
                    "place feature minecraft:spruce 16 -60 23",
                    "place feature minecraft:spruce 22 -60 32",
                    "place feature minecraft:spruce 13 -60 40",
                    "place feature minecraft:oak -13 -60 -8",
                    "place feature minecraft:fancy_oak -20 -60 -17",
                    "place feature minecraft:birch -10 -60 -23",
                    "place feature minecraft:oak 2 -60 -27",
                    "place feature minecraft:oak 14 -60 -9",
                    "place feature minecraft:birch 21 -60 -18",
                    "place feature minecraft:fancy_oak 12 -60 -26");

    private static final int SCORES = 4;
    private static final String SHOW_SCOREBOARD = "scoreboard objectives setdisplay sidebar";
    private static final int LOAD_TIMEOUT_TICKS = 2400;
    private static final int TIMEOUT_TICKS = 200;
    private static final int IDLE_TICKS = 5;
    private static final int READ_TICKS = 16;
    private static final int HELP_TICKS = 40;
    private static final String AVOID = "Avoid Vanilla HUD";

    /** For the short caption and where the elements went. */
    private static final int READING_TICKS = 20;

    private static final String HIDE_BOSS_BAR = "bossbar set dragon players";

    /** The elements reach this far down after they made room, in pixels of the GUI. */
    private static final int CAPTION_BELOW_ELEMENTS = 150;

    /** From the right side, so that the stopwatch at the top centre covers no element. */
    private static final int BESIDE_THE_STOPWATCH = 175;

    private static final Vec2 STACK_MOVE = new Vec2(70.0F, 8.0F);

    /** Down by more than HudElementEditor.SNAP_DISTANCE, or it would link again. */
    private static final Vec2 UNLINK_MOVE = new Vec2(125.0F, 12.0F);

    private static int drawnFrames;

    private final ClientGameTestContext context;
    private final TestDedicatedServerContext server;
    private final ScreenMouse mouse;
    private final List<String> faults = new ArrayList<>();

    private HudRendererLibShowcase(
            final ClientGameTestContext context, final TestDedicatedServerContext server) {
        this.context = context;
        this.server = server;
        this.mouse = new ScreenMouse(context, () -> drawnFrames);
    }

    public static void film(final ClientGameTestContext context) {
        ClientGameTestServers.withDedicatedServer(
                context,
                ClientGameTestServers.flatServerProperties(),
                "HudRendererLib showcase",
                server -> {
                    server.runOnServer(HudRendererLibShowcase::buildScenery);
                    context.runOnClient(
                            client -> {
                                HudElementRegistry.addLast(FRAME_COUNTER, _ -> drawnFrames++);
                                DemoElements.register();
                            });
                },
                server -> new HudRendererLibShowcase(context, server).film());
    }

    private static void buildScenery(final MinecraftServer server) {
        final ServerLevel level = server.overworld();
        ChunkPos.rangeClosed(new ChunkPos(0, 0), SNOW_CHUNKS)
                .forEach(
                        chunk -> {
                            level.getChunk(chunk.x(), chunk.z(), ChunkStatus.FULL, true);
                            level.setChunkForced(chunk.x(), chunk.z(), true);
                            for (final BlockPos ground :
                                    BlockPos.betweenClosed(
                                            chunk.getBlockAt(0, GROUND, 0),
                                            chunk.getBlockAt(15, GROUND, 15))) {
                                if (ground.getZ() >= SNOW_FROM_Z) {
                                    level.setBlockAndUpdate(
                                            ground, Blocks.SNOW_BLOCK.defaultBlockState());
                                }
                            }
                        });
        if (!level.getBlockState(new BlockPos(0, GROUND, 0)).is(Blocks.GRASS_BLOCK)) {
            throw new AssertionError("The flat world's grass is not at y " + GROUND);
        }
        SCENERY.forEach(command -> run(server, command));
    }

    private void film() {
        // At the top it would cover the names of the settings.
        ClientGameTestRecorder.placePerformanceOverlay(
                this.context, PerformanceOverlayPlacement.BOTTOM_LEFT);
        this.server.runOnServer(
                minecraftServer -> {
                    minecraftServer
                            .getPlayerList()
                            .op(
                                    minecraftServer
                                            .getPlayerList()
                                            .getPlayers()
                                            .getFirst()
                                            .nameAndId());
                    run(
                            minecraftServer,
                            "item replace entity @a weapon.mainhand with diamond_pickaxe"
                                    + "[enchantments={efficiency:5,unbreaking:3},damage=313]");
                });
        this.context.waitTicks(TOOL_NAME_TICKS);
        this.arrive(TO_THE_GRASS);
        this.editor();
        this.arrive(TO_THE_SNOW);
        this.styles();
        this.opacity();
        this.gameHud();
        check(this.faults.isEmpty(), String.join("\n", this.faults));
    }

    private void editor() {
        this.stage(
                "link",
                "Link elements",
                "Numpad Plus: drop an element beside another one, and they stay together",
                () -> {
                    this.openEditor();
                    this.mouse.drag(this.centre(DemoElements.HELD_ITEM), this.placeBelowPosition());
                    this.requireLink(true);
                    this.rest(READ_TICKS);
                    this.closeEditor();
                });
        this.stage(
                "move",
                "Move a stack",
                "Drag the first element, and the linked ones come along",
                () -> {
                    this.openEditor();
                    final Vec2 from = this.centre(DemoElements.POSITION);
                    final Vec2 linkedFrom = this.centre(DemoElements.HELD_ITEM);
                    this.mouse.drag(from, from.add(STACK_MOVE));
                    this.requireLink(true);
                    check(
                            this.centre(DemoElements.HELD_ITEM).distanceToSqr(linkedFrom) > 1.0F,
                            "The linked element must move along");
                    this.rest(READ_TICKS);
                    this.closeEditor();
                });
        this.stage(
                "unlink",
                "Take a stack apart",
                "Drag an element out of its stack to unlink it",
                () -> {
                    this.openEditor();
                    final Vec2 from = this.centre(DemoElements.HELD_ITEM);
                    this.mouse.drag(from, from.add(UNLINK_MOVE));
                    this.requireLink(false);
                    this.rest(READ_TICKS);
                    this.closeEditor();
                });
        this.stage(
                "help",
                "Help in the editor",
                "Point at Help to see every key",
                () -> {
                    this.openEditor();
                    this.mouse.pointAtButton("Help");
                    this.rest(HELP_TICKS);
                    this.context.getInput().pressKey(InputConstants.KEY_ESCAPE);
                    this.context.waitFor(client -> client.gui.screen() == null, TIMEOUT_TICKS);
                });
        this.stage(
                "keys",
                "Keys in the editor",
                "Arrow keys, with Ctrl or Shift for bigger steps. Space changes the anchor, Undo puts it back",
                () -> {
                    this.openEditor();
                    this.mouse.click(this.centre(DemoElements.POSITION));
                    this.press(InputConstants.KEY_RIGHT, 0, 4);
                    this.context.getInput().holdControl();
                    this.press(InputConstants.KEY_RIGHT, InputConstants.MOD_CONTROL, 4);
                    this.context.getInput().releaseControl();
                    this.context.getInput().holdShift();
                    this.press(InputConstants.KEY_RIGHT, InputConstants.MOD_SHIFT, 4);
                    this.context.getInput().releaseShift();
                    this.press(InputConstants.KEY_SPACE, 0, 2);
                    this.rest(READ_TICKS);
                    this.mouse.clickButton("Undo & Close");
                    this.context.waitFor(client -> client.gui.screen() == null, TIMEOUT_TICKS);
                });
    }

    /** The way of a real key, because TestInputImpl.pressOrReleaseKey passes no modifiers on. */
    private void press(final int key, final int modifiers, final int times) {
        for (int press = 0; press < times; press++) {
            this.sendKey(InputConstants.PRESS, key, modifiers);
            this.context.waitTicks(ClientGameTestPlayerActions.VISIBLE_PRESS_TICKS);
            this.sendKey(InputConstants.RELEASE, key, modifiers);
            this.context.waitTicks(ClientGameTestPlayerActions.RELEASED_GAP_TICKS);
        }
    }

    private void sendKey(final int action, final int key, final int modifiers) {
        this.context.runOnClient(
                client ->
                        client.keyboardHandler.keyPress(
                                client.getWindow().handle(),
                                action,
                                new KeyEvent(key, 0, modifiers, false)));
    }

    private void styles() {
        for (final EnumTextStyle style :
                List.of(EnumTextStyle.SHADOW, EnumTextStyle.OUTLINE, EnumTextStyle.BACKDROP)) {
            this.stage(
                    "style." + style.name().toLowerCase(Locale.ROOT),
                    "Text Style: " + style,
                    switch (style) {
                        case SHADOW ->
                                "Numpad Enter opens the settings. This is the game's own shadow";
                        case OUTLINE -> "Every letter gets a dark outline";
                        case BACKDROP -> "A dark box behind every element, which is the default";
                    },
                    () -> {
                        if (style == EnumTextStyle.SHADOW) {
                            ClientGameTestStages.allowNewStart(
                                    this.context, "Light text is hard to read in front of snow");
                        }
                        this.openConfig();
                        this.mouse.search("Text Style");
                        this.mouse.choose("Text Style", style.toString());
                        this.mouse.saveConfig();
                        check(
                                this.context.computeOnClient(
                                        _ -> ConfigUtils.getConfig().textStyle == style),
                                "The text style must be " + style);
                    });
        }
    }

    private void opacity() {
        this.stage(
                "opacity.low",
                "Backdrop Opacity",
                "At the lowest setting the backdrop is clear",
                () -> this.chooseOpacity(0));
        this.stage(
                "opacity.high",
                "Backdrop Opacity",
                "At the highest setting the backdrop is solid",
                () -> this.chooseOpacity(HudRendererLib.MAX_OPACITY_PERCENT));
    }

    private void chooseOpacity(final int percent) {
        this.openConfig();
        this.mouse.search("Backdrop Opacity");
        this.mouse.slide(
                "Backdrop Opacity (%)", (float) percent / HudRendererLib.MAX_OPACITY_PERCENT);
        this.mouse.saveConfig();
        check(
                this.context.computeOnClient(
                        _ -> ConfigUtils.getConfig().backdropOpacity == percent),
                "The backdrop opacity must be " + percent + " percent");
    }

    private void gameHud() {
        this.context.runOnClient(
                _ -> {
                    ConfigUtils.getConfig().backdropOpacity =
                            HudRendererLib.DEFAULT_BACKDROP_OPACITY_PERCENT;
                    DemoElements.stackAtRight();
                });
        this.server.runOnServer(HudRendererLibShowcase::prepareScoreboard);
        // clear of the chat, which shows the answers to the commands
        ClientGameTestRecorder.placePerformanceOverlay(
                this.context, PerformanceOverlayPlacement.TOP_LEFT);
        this.stage(
                "game_hud.on",
                AVOID,
                "The elements make room for a scoreboard",
                () -> {
                    this.type(SHOW_SCOREBOARD + " kills");
                    this.context.waitFor(_ -> hasMadeRoom(), TIMEOUT_TICKS);
                });
        this.stage(
                "game_hud.gone",
                AVOID,
                "Without the scoreboard they go back to their place",
                () -> {
                    this.type(SHOW_SCOREBOARD);
                    this.context.waitFor(_ -> !hasMadeRoom(), TIMEOUT_TICKS);
                });
        // the captions stand where the elements of these scenes do
        ClientGameTestRecorder.keepCaptionBelow(this.context, CAPTION_BELOW_ELEMENTS);
        this.context.runOnClient(
                _ -> DemoElements.stackAtTop(HudRendererLib.DEFAULT_SCREEN_MARGIN));
        ClientGameTestCommands.clearChat(this.context);
        this.stage(
                "game_hud.effects",
                AVOID,
                "The elements make room for status effects",
                () -> {
                    this.type("effect give @s haste infinite");
                    this.context.waitFor(_ -> hasMadeRoom(), TIMEOUT_TICKS);
                });
        // at the top it would cover the name of the setting
        ClientGameTestCommands.clearChat(this.context);
        ClientGameTestRecorder.placePerformanceOverlay(
                this.context, PerformanceOverlayPlacement.BOTTOM_LEFT);
        this.stage(
                "effects.hidden",
                "Show Vanilla Status Effects",
                "Hides the game's icons, for a mod with a list of its own",
                () -> {
                    this.openConfig();
                    this.mouse.search("Show Vanilla");
                    this.mouse.toggle("Show Vanilla Status Effects");
                    this.mouse.saveConfig();
                    this.context.waitFor(_ -> !hasMadeRoom(), TIMEOUT_TICKS);
                });
        ClientGameTestRecorder.placePerformanceOverlay(
                this.context, PerformanceOverlayPlacement.TOP_LEFT);
        this.server.runOnServer(server -> run(server, "effect clear @a"));
        this.context.runOnClient(_ -> ConfigUtils.getConfig().showVanillaStatusEffects = true);
        this.server.runOnServer(
                server -> {
                    run(server, "bossbar add dragon \"Ender Dragon\"");
                    run(server, "bossbar set dragon color pink");
                    run(server, "bossbar set dragon value 80");
                });
        this.comeAndGo(
                "game_hud.boss_bar",
                "The elements make room for a boss bar",
                BESIDE_THE_STOPWATCH,
                HIDE_BOSS_BAR + " @a",
                HIDE_BOSS_BAR);
        ClientGameTestRecorder.keepCaptionBelow(this.context, 0);
        this.context.runOnClient(_ -> DemoElements.standBesideHotbar());
        ClientGameTestCommands.clearChat(this.context);
        this.stage(
                "game_hud.off_hand",
                AVOID,
                "The elements make room for the off-hand slot beside the hotbar",
                () -> {
                    this.click(options -> options.keySwapOffhand);
                    this.context.waitFor(_ -> hasMadeRoom(), TIMEOUT_TICKS);
                    this.rest(READING_TICKS);
                    this.click(options -> options.keySwapOffhand);
                    this.context.waitFor(_ -> !hasMadeRoom(), TIMEOUT_TICKS);
                });
        this.context.runOnClient(
                _ -> {
                    DemoElements.stackAtSubtitles();
                    InputOverlay.setOnLeft(true);
                });
        this.stage(
                "game_hud.subtitles",
                AVOID,
                "The elements make room for the game's subtitles",
                () -> {
                    this.click(options -> options.keyAttack);
                    this.context.waitFor(_ -> hasMadeRoom(), TIMEOUT_TICKS);
                });
    }

    private void click(final Function<Options, KeyMapping> key) {
        ClientGameTestPlayerActions.click(this.context, key);
    }

    private void comeAndGo(
            final String name,
            final String subtitle,
            final int distance,
            final String show,
            final String hide) {
        this.context.runOnClient(_ -> DemoElements.stackAtTop(distance));
        ClientGameTestCommands.clearChat(this.context);
        this.stage(
                name,
                AVOID,
                subtitle,
                () -> {
                    this.type(show);
                    this.context.waitFor(_ -> hasMadeRoom(), TIMEOUT_TICKS);
                    this.rest(READING_TICKS);
                    this.type(hide);
                    this.context.waitFor(_ -> !hasMadeRoom(), TIMEOUT_TICKS);
                });
    }

    /** It exists, but nobody sees it yet. */
    private static void prepareScoreboard(final MinecraftServer server) {
        run(server, "scoreboard objectives add kills dummy \"Kills\"");
        for (int player = 0; player < SCORES; player++) {
            run(
                    server,
                    "scoreboard players set Player_%c kills %d"
                            .formatted((char) ('A' + player), SCORES - player));
        }
    }

    private static boolean hasMadeRoom() {
        final CoreSettings position = DemoElements.settings(DemoElements.POSITION);
        return position.shiftX != 0 || position.shiftY != 0;
    }

    /**
     * Between two scenes: puts the player in place and has the client build the terrain on every
     * side, off camera.
     */
    private void arrive(final float yaw) {
        this.server.runOnServer(
                minecraftServer -> {
                    final ServerPlayer player =
                            minecraftServer.getPlayerList().getPlayers().getFirst();
                    player.teleportTo(
                            player.level(), STAND.x, STAND.y, STAND.z, Set.of(), yaw, DOWN, true);
                });
        this.context.waitFor(
                client -> client.player.position().distanceTo(STAND) < 0.01D, LOAD_TIMEOUT_TICKS);
        for (final Direction side : Direction.Plane.HORIZONTAL) {
            this.look(side.toYRot());
        }
        this.look(yaw);
        ClientGameTestCommands.clearChat(this.context);
    }

    private void look(final float yaw) {
        this.context.runOnClient(client -> client.player.setYRot(yaw));
        this.context.waitTick();
        ClientGameTestWaits.waitForWholeView(this.context, IDLE_TICKS, LOAD_TIMEOUT_TICKS);
    }

    private void stage(
            final String name, final String title, final String subtitle, final Runnable action) {
        final String id = "hudrendererlib." + name;
        ClientGameTestStages.markStage(id);
        ClientGameTestRecorder.showStep(this.context, id, title, subtitle);
        this.collectFault(id, action);
        this.collectFault(id, () -> ClientGameTestStages.endStage(this.context, id));
        // A scene that failed may leave its screen open for the next one.
        this.context.runOnClient(client -> client.gui.setScreen(null));
    }

    /** A run takes long, so it reports the faults of every scene together. */
    private void collectFault(final String id, final Runnable step) {
        try {
            step.run();
        } catch (final AssertionError fault) {
            this.faults.add(id + ": " + fault.getMessage());
        }
    }

    /** The picture may stand still while the viewer reads it. */
    private void rest(final int ticks) {
        ClientGameTestStages.hold(this.context, ticks);
    }

    private void type(final String command) {
        ClientGameTestStages.hold(() -> ClientGameTestCommands.typeCommand(this.context, command));
    }

    private void openConfig() {
        this.mouse.openConfig(KeyMapping.get("key.hudrendererlib.openConfig"));
    }

    private void openEditor() {
        this.context.getInput().pressKey(ModKeys.OPEN_ELEMENT_EDITOR);
        this.context.waitForScreen(HudElementEditor.class);
        // The recorder logs the cursor from its first move on, and a glide would seem to start
        // fast.
        ClientGameTestMouse.glideTo(
                this.context,
                this.context.computeOnClient(
                        client ->
                                new Vec2(
                                        client.gui.screen().width / 2.0F + 1.0F,
                                        client.gui.screen().height / 2.0F)));
        this.rest(4);
    }

    private void closeEditor() {
        this.mouse.clickButton("Save & Close");
        this.context.waitFor(client -> client.gui.screen() == null, TIMEOUT_TICKS);
    }

    private Vec2 centre(final IBasicCoreHudElement<DemoElements.Settings> element) {
        return this.context.computeOnClient(
                _ -> {
                    final ElementCorners corners = DemoElements.corners(element);
                    return new Vec2(
                            (corners.left + corners.right) / 2.0F,
                            (corners.top + corners.bottom) / 2.0F);
                });
    }

    /** The middle of the Held Item element when it hangs below the Position element. */
    private Vec2 placeBelowPosition() {
        return this.context.computeOnClient(
                _ -> {
                    final ElementCorners position = DemoElements.corners(DemoElements.POSITION);
                    final ElementCorners own = DemoElements.corners(DemoElements.HELD_ITEM);
                    return new Vec2(
                            position.left + (own.right - own.left) / 2.0F,
                            position.bottom + (own.bottom - own.top) / 2.0F);
                });
    }

    private void requireLink(final boolean isLinked) {
        final EnumLinkSide side =
                this.context.computeOnClient(
                        _ -> DemoElements.settings(DemoElements.HELD_ITEM).link.side);
        check(
                side == (isLinked ? EnumLinkSide.BELOW : EnumLinkSide.NONE),
                "The Held Item element has the link %s, with its middle at %s and that of Position at %s"
                        .formatted(
                                side,
                                text(this.centre(DemoElements.HELD_ITEM)),
                                text(this.centre(DemoElements.POSITION))));
    }

    private static String text(final Vec2 place) {
        return place.x + ", " + place.y;
    }

    private static void run(final MinecraftServer server, final String command) {
        server.getCommands()
                .performPrefixedCommand(
                        server.createCommandSourceStack()
                                .withPermission(PermissionSet.ALL_PERMISSIONS)
                                .withSuppressedOutput(),
                        command);
    }

    private static void check(final boolean condition, final String failure) {
        if (!condition) {
            throw new AssertionError(failure);
        }
    }
}
