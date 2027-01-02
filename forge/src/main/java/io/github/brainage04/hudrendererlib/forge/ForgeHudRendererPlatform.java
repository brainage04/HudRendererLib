package io.github.brainage04.hudrendererlib.forge;

import io.github.brainage04.hudrendererlib.HudRendererLib;
import io.github.brainage04.hudrendererlib.hud.core.HudRenderer;
import io.github.brainage04.hudrendererlib.hud.core.ICoreHudElement;
import io.github.brainage04.hudrendererlib.platform.IHudRendererPlatform;
import io.github.brainage04.hudrendererlib.util.EnumVanillaHudLayer;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.commands.Commands;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraftforge.client.event.AddGuiOverlayLayersEvent;
import net.minecraftforge.client.event.RegisterClientCommandsEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.gui.overlay.ForgeLayer;
import net.minecraftforge.client.gui.overlay.ForgeLayeredDraw;
import net.minecraftforge.event.TickEvent;

public final class ForgeHudRendererPlatform implements IHudRendererPlatform {
    private static final float HALF_HEART_ROUNDING = 0.5F;
    private static final int MAX_VEHICLE_HEARTS = 30;
    private final List<ClientCommandRegistration> clientCommands = new ArrayList<>();
    private final List<KeyMapping> keyMappings = new ArrayList<>();
    private final List<Consumer<Minecraft>> endClientTickListeners = new ArrayList<>();
    private final EnumMap<EnumVanillaHudLayer, ElementLayers> hudElements =
            new EnumMap<>(EnumVanillaHudLayer.class);

    public ForgeHudRendererPlatform() {
        for (EnumVanillaHudLayer anchor : EnumVanillaHudLayer.values()) {
            this.hudElements.put(anchor, new ElementLayers());
        }
        RegisterKeyMappingsEvent.BUS.addListener(this::onRegisterKeyMappings);
        AddGuiOverlayLayersEvent.BUS.addListener(this::onAddGuiOverlayLayers);
        RegisterClientCommandsEvent.BUS.addListener(this::onRegisterClientCommands);
        TickEvent.ClientTickEvent.Post.BUS.addListener(this::onEndClientTick);
    }

    @Override
    public void registerClientCommand(final String literal, final Consumer<Minecraft> action) {
        this.clientCommands.add(new ClientCommandRegistration(literal, action));
    }

    @Override
    public void registerKeyCategory(final KeyMapping.Category category) {
        // Forge reads custom categories registered through KeyMapping.Category.register.
    }

    @Override
    public void registerKeyMapping(final KeyMapping keyMapping) {
        this.keyMappings.add(keyMapping);
    }

    @Override
    public void registerEndClientTick(final Consumer<Minecraft> listener) {
        this.endClientTickListeners.add(listener);
    }

    @Override
    public void registerHudElement(
            final EnumVanillaHudLayer anchor,
            final boolean before,
            final Identifier id,
            final ICoreHudElement<?> element) {
        final ElementLayers layers = this.hudElements.get(anchor);
        if (before) {
            layers.before.add(element);
        } else {
            layers.after.addFirst(element);
        }
    }

    private void onRegisterKeyMappings(final RegisterKeyMappingsEvent event) {
        this.keyMappings.forEach(event::register);
    }

    private void onAddGuiOverlayLayers(final AddGuiOverlayLayersEvent event) {
        final ForgeLayeredDraw layeredDraw = event.getLayeredDraw();
        // Install both attachment points even when empty. Mods can register elements after this
        // one-shot event, just as they can with Fabric's HUD registry.
        for (EnumVanillaHudLayer anchor : EnumVanillaHudLayer.values()) {
            final ElementLayers layers = this.hudElements.get(anchor);
            final StackTarget target = layerTarget(anchor);
            final String name = anchor.name().toLowerCase(Locale.ROOT);
            layeredDraw.addBelow(
                    target.stack(),
                    Identifier.fromNamespaceAndPath(HudRendererLib.MOD_ID, name + "-before"),
                    target.layer(),
                    elementLayer(anchor, layers.before));
            layeredDraw.addAbove(
                    target.stack(),
                    Identifier.fromNamespaceAndPath(HudRendererLib.MOD_ID, name + "-after"),
                    target.layer(),
                    elementLayer(anchor, layers.after));
        }
    }

    private static ForgeLayer elementLayer(
            final EnumVanillaHudLayer anchor, final List<ICoreHudElement<?>> elements) {
        return (graphics, deltaTracker) -> {
            if (!isDrawn(anchor, Minecraft.getInstance())) {
                return;
            }
            // A late attachment (including addFirst) takes effect next frame.
            for (ICoreHudElement<?> element : elements) {
                HudRenderer.extract(element, graphics, deltaTracker);
            }
        };
    }

    private static StackTarget layerTarget(final EnumVanillaHudLayer layer) {
        return switch (layer) {
            case CAMERA_OVERLAYS ->
                    new StackTarget(
                            ForgeLayeredDraw.PRE_SLEEP_STACK, ForgeLayeredDraw.CAMERA_OVERLAY);
            case CROSSHAIR ->
                    new StackTarget(ForgeLayeredDraw.PRE_SLEEP_STACK, ForgeLayeredDraw.CROSSHAIR);
            case SPECTATOR_MENU ->
                    new StackTarget(
                            ForgeLayeredDraw.HOTBAR_AND_DECOS, ForgeLayeredDraw.SPECTATOR_HOTBAR);
            case HOTBAR ->
                    new StackTarget(
                            ForgeLayeredDraw.HOTBAR_AND_DECOS, ForgeLayeredDraw.ITEM_HOTBAR);
            case ARMOR_BAR, HEALTH_BAR, FOOD_BAR, AIR_BAR ->
                    new StackTarget(ForgeLayeredDraw.HOTBAR_AND_DECOS, ForgeLayeredDraw.HEALTH_BAR);
            case MOUNT_HEALTH ->
                    new StackTarget(
                            ForgeLayeredDraw.HOTBAR_AND_DECOS, ForgeLayeredDraw.VEHICLE_HEALTH);
            case INFO_BAR ->
                    new StackTarget(ForgeLayeredDraw.HOTBAR_AND_DECOS, ForgeLayeredDraw.BACKGROUND);
            case EXPERIENCE_LEVEL ->
                    new StackTarget(
                            ForgeLayeredDraw.HOTBAR_AND_DECOS, ForgeLayeredDraw.EXPERIENCE_LEVEL);
            case INFO_BAR_FOREGROUND ->
                    new StackTarget(
                            ForgeLayeredDraw.HOTBAR_AND_DECOS, ForgeLayeredDraw.CONTEXTUAL_INFO);
            case HELD_ITEM_TOOLTIP ->
                    new StackTarget(
                            ForgeLayeredDraw.HOTBAR_AND_DECOS, ForgeLayeredDraw.SELECTED_ITEM_NAME);
            case SPECTATOR_TOOLTIP ->
                    new StackTarget(
                            ForgeLayeredDraw.HOTBAR_AND_DECOS, ForgeLayeredDraw.SPECTATOR_ACTION);
            case STATUS_EFFECTS ->
                    new StackTarget(
                            ForgeLayeredDraw.PRE_SLEEP_STACK, ForgeLayeredDraw.POTION_EFFECTS);
            case BOSS_BAR ->
                    new StackTarget(
                            ForgeLayeredDraw.PRE_SLEEP_STACK, ForgeLayeredDraw.BOSS_OVERLAY);
            case SLEEP ->
                    new StackTarget(ForgeLayeredDraw.VANILLA_ROOT, ForgeLayeredDraw.SLEEP_OVERLAY);
            case DEMO_TIMER ->
                    new StackTarget(
                            ForgeLayeredDraw.POST_SLEEP_STACK, ForgeLayeredDraw.DEMO_OVERLAY);
            case SCOREBOARD ->
                    new StackTarget(ForgeLayeredDraw.POST_SLEEP_STACK, ForgeLayeredDraw.SCOREBOARD);
            case OVERLAY_MESSAGE ->
                    new StackTarget(
                            ForgeLayeredDraw.POST_SLEEP_STACK, ForgeLayeredDraw.HOTBAR_MESSAGE);
            case TITLE ->
                    new StackTarget(
                            ForgeLayeredDraw.POST_SLEEP_STACK, ForgeLayeredDraw.TITLE_OVERLAY);
            case CHAT ->
                    new StackTarget(
                            ForgeLayeredDraw.POST_SLEEP_STACK, ForgeLayeredDraw.CHAT_OVERLAY);
            case PLAYER_LIST ->
                    new StackTarget(ForgeLayeredDraw.POST_SLEEP_STACK, ForgeLayeredDraw.TAB_LIST);
            case SUBTITLES ->
                    new StackTarget(
                            ForgeLayeredDraw.VANILLA_ROOT, ForgeLayeredDraw.SUBTITLE_OVERLAY);
        };
    }

    /**
     * Whether the game draws {@code layer} this frame: the guards around each call in vanilla
     * {@code Hud.extractRenderState}/{@code extractHotbarAndDecorations}/{@code
     * extractPlayerHealth}, which is where Fabric draws the elements attached to it.
     */
    private static boolean isDrawn(final EnumVanillaHudLayer layer, final Minecraft minecraft) {
        final boolean hudHidden = minecraft.gui.hud.isHidden();
        if (layer == EnumVanillaHudLayer.SLEEP) {
            return true;
        }
        if (layer == EnumVanillaHudLayer.SUBTITLES) {
            final Screen screen = minecraft.gui.screen();
            return !hudHidden || screen != null && screen.isInGameUi();
        }
        if (hudHidden) {
            return false;
        }

        final MultiPlayerGameMode gameMode = minecraft.gameMode;
        final boolean spectatorMode =
                gameMode != null && gameMode.getPlayerMode() == GameType.SPECTATOR;
        return switch (layer) {
            case SPECTATOR_MENU -> spectatorMode;
            case HOTBAR, HELD_ITEM_TOOLTIP -> !spectatorMode;
            case SPECTATOR_TOOLTIP ->
                    spectatorMode && minecraft.player != null && minecraft.player.isSpectator();
            case ARMOR_BAR, HEALTH_BAR, AIR_BAR -> playerHealthDrawn(minecraft);
            case FOOD_BAR -> playerHealthDrawn(minecraft) && vehicleMaxHearts(minecraft) == 0;
            case EXPERIENCE_LEVEL ->
                    gameMode != null
                            && gameMode.hasExperience()
                            && minecraft.player != null
                            && minecraft.player.experienceLevel > 0;
            default -> true;
        };
    }

    private static boolean playerHealthDrawn(final Minecraft minecraft) {
        return minecraft.gameMode != null
                && minecraft.gameMode.canHurtPlayer()
                && minecraft.getCameraEntity() instanceof Player;
    }

    private static int vehicleMaxHearts(final Minecraft minecraft) {
        if (!(minecraft.getCameraEntity() instanceof Player player)) {
            return 0;
        }
        if (!(player.getVehicle() instanceof LivingEntity vehicle)
                || !vehicle.showVehicleHealth()) {
            return 0;
        }
        return Math.min(
                (int) (vehicle.getMaxHealth() + HALF_HEART_ROUNDING) / 2, MAX_VEHICLE_HEARTS);
    }

    private void onRegisterClientCommands(final RegisterClientCommandsEvent event) {
        for (ClientCommandRegistration registration : this.clientCommands) {
            event.getDispatcher()
                    .register(
                            Commands.literal(registration.literal())
                                    .executes(
                                            context -> {
                                                final Minecraft client = Minecraft.getInstance();
                                                client.schedule(
                                                        () -> registration.action().accept(client));
                                                return 1;
                                            }));
        }
    }

    private void onEndClientTick(final TickEvent.ClientTickEvent.Post event) {
        final Minecraft client = Minecraft.getInstance();
        for (Consumer<Minecraft> listener : this.endClientTickListeners) {
            listener.accept(client);
        }
    }

    private record ClientCommandRegistration(String literal, Consumer<Minecraft> action) {}

    private record StackTarget(Identifier stack, Identifier layer) {}

    private static final class ElementLayers {
        private final List<ICoreHudElement<?>> before = new CopyOnWriteArrayList<>();
        private final List<ICoreHudElement<?>> after = new CopyOnWriteArrayList<>();
    }
}
