package io.github.brainage04.hudrendererlib.neoforge;

import io.github.brainage04.hudrendererlib.HudRendererLib;
import io.github.brainage04.hudrendererlib.hud.core.HudRenderer;
import io.github.brainage04.hudrendererlib.hud.core.ICoreHudElement;
import io.github.brainage04.hudrendererlib.platform.IHudRendererPlatform;
import io.github.brainage04.hudrendererlib.util.EnumVanillaHudLayer;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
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
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.gui.GuiLayer;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.NeoForge;

public final class NeoForgeHudRendererPlatform implements IHudRendererPlatform {
    private static final float HALF_HEART_ROUNDING = 0.5F;
    private static final int MAX_VEHICLE_HEARTS = 30;
    private final List<ClientCommandRegistration> clientCommands = new ArrayList<>();
    private final List<KeyMapping.Category> keyCategories = new ArrayList<>();
    private final List<KeyMapping> keyMappings = new ArrayList<>();
    private final List<Consumer<Minecraft>> endClientTickListeners = new ArrayList<>();
    private final EnumMap<EnumVanillaHudLayer, ElementLayers> hudElements =
            new EnumMap<>(EnumVanillaHudLayer.class);

    public NeoForgeHudRendererPlatform(final IEventBus modBus) {
        for (EnumVanillaHudLayer anchor : EnumVanillaHudLayer.values()) {
            this.hudElements.put(anchor, new ElementLayers());
        }
        modBus.addListener(this::onRegisterKeyMappings);
        modBus.addListener(this::onRegisterGuiLayers);
        NeoForge.EVENT_BUS.addListener(this::onRegisterClientCommands);
        NeoForge.EVENT_BUS.addListener(this::onEndClientTick);
    }

    @Override
    public void registerClientCommand(final String literal, final Consumer<Minecraft> action) {
        this.clientCommands.add(new ClientCommandRegistration(literal, action));
    }

    @Override
    public void registerKeyCategory(final KeyMapping.Category category) {
        this.keyCategories.add(category);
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
        this.keyCategories.forEach(event::registerCategory);
        this.keyMappings.forEach(event::register);
    }

    private void onRegisterGuiLayers(final RegisterGuiLayersEvent event) {
        // Install both attachment points even when empty. Mods can register elements after this
        // one-shot event, just as they can with Fabric's HUD registry.
        for (EnumVanillaHudLayer anchor : EnumVanillaHudLayer.values()) {
            final ElementLayers layers = this.hudElements.get(anchor);
            final String name = anchor.name().toLowerCase(java.util.Locale.ROOT);
            event.registerBelow(
                    layerId(anchor),
                    Identifier.fromNamespaceAndPath(HudRendererLib.MOD_ID, name + "-before"),
                    elementLayer(anchor, layers.before));
            event.registerAbove(
                    layerId(anchor),
                    Identifier.fromNamespaceAndPath(HudRendererLib.MOD_ID, name + "-after"),
                    elementLayer(anchor, layers.after));
        }
    }

    private static GuiLayer elementLayer(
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

    private static Identifier layerId(final EnumVanillaHudLayer layer) {
        return switch (layer) {
            case CAMERA_OVERLAYS -> VanillaGuiLayers.CAMERA_OVERLAYS;
            case CROSSHAIR -> VanillaGuiLayers.CROSSHAIR;
            // NeoForge draws the spectator menu in its hotbar layer.
            case SPECTATOR_MENU, HOTBAR -> VanillaGuiLayers.HOTBAR;
            case ARMOR_BAR -> VanillaGuiLayers.ARMOR_LEVEL;
            case HEALTH_BAR -> VanillaGuiLayers.PLAYER_HEALTH;
            case FOOD_BAR -> VanillaGuiLayers.FOOD_LEVEL;
            case AIR_BAR -> VanillaGuiLayers.AIR_LEVEL;
            case MOUNT_HEALTH -> VanillaGuiLayers.VEHICLE_HEALTH;
            case INFO_BAR -> VanillaGuiLayers.CONTEXTUAL_INFO_BAR_BACKGROUND;
            case EXPERIENCE_LEVEL -> VanillaGuiLayers.EXPERIENCE_LEVEL;
            case INFO_BAR_FOREGROUND -> VanillaGuiLayers.CONTEXTUAL_INFO_BAR;
            case HELD_ITEM_TOOLTIP -> VanillaGuiLayers.SELECTED_ITEM_NAME;
            case SPECTATOR_TOOLTIP -> VanillaGuiLayers.SPECTATOR_TOOLTIP;
            case STATUS_EFFECTS -> VanillaGuiLayers.EFFECTS;
            case BOSS_BAR -> VanillaGuiLayers.BOSS_OVERLAY;
            case SLEEP -> VanillaGuiLayers.SLEEP_OVERLAY;
            case DEMO_TIMER -> VanillaGuiLayers.DEMO_OVERLAY;
            case SCOREBOARD -> VanillaGuiLayers.SCOREBOARD_SIDEBAR;
            case OVERLAY_MESSAGE -> VanillaGuiLayers.OVERLAY_MESSAGE;
            case TITLE -> VanillaGuiLayers.TITLE;
            case CHAT -> VanillaGuiLayers.CHAT;
            case PLAYER_LIST -> VanillaGuiLayers.TAB_LIST;
            case SUBTITLES -> VanillaGuiLayers.SUBTITLE_OVERLAY;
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

    private void onEndClientTick(final ClientTickEvent.Post event) {
        final Minecraft client = Minecraft.getInstance();
        for (Consumer<Minecraft> listener : this.endClientTickListeners) {
            listener.accept(client);
        }
    }

    private record ClientCommandRegistration(String literal, Consumer<Minecraft> action) {}

    private static final class ElementLayers {
        private final List<ICoreHudElement<?>> before = new CopyOnWriteArrayList<>();
        private final List<ICoreHudElement<?>> after = new CopyOnWriteArrayList<>();
    }
}
