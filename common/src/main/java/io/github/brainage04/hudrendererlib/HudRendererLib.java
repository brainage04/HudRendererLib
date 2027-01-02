package io.github.brainage04.hudrendererlib;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.brainage04.hudrendererlib.command.ModCommands;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.EnumNumberSpacing;
import io.github.brainage04.hudrendererlib.config.core.EnumTextAlignment;
import io.github.brainage04.hudrendererlib.config.core.EnumTextStyle;
import io.github.brainage04.hudrendererlib.config.core.HudRendererLibConfig;
import io.github.brainage04.hudrendererlib.config.core.ICoreSettingsContainer;
import io.github.brainage04.hudrendererlib.config.overrides.core.EnumNumberSpacingOverride;
import io.github.brainage04.hudrendererlib.config.overrides.core.EnumTextAlignmentOverride;
import io.github.brainage04.hudrendererlib.config.overrides.core.EnumTextStyleOverride;
import io.github.brainage04.hudrendererlib.config.overrides.custom.LineSettingsGui;
import io.github.brainage04.hudrendererlib.hud.core.HudRenderer;
import io.github.brainage04.hudrendererlib.hud.core.ICoreHudElement;
import io.github.brainage04.hudrendererlib.keys.ModKeys;
import io.github.brainage04.hudrendererlib.platform.IHudRendererPlatform;
import io.github.brainage04.hudrendererlib.util.ConfigUtils;
import io.github.brainage04.hudrendererlib.util.LayerInfo;
import io.github.brainage04.hudrendererlib.util.ScreenUtils;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BooleanSupplier;
import me.shedaniel.autoconfig.AutoConfig;
import me.shedaniel.autoconfig.ConfigData;
import me.shedaniel.autoconfig.serializer.ConfigSerializer;
import me.shedaniel.autoconfig.serializer.GsonConfigSerializer;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import org.lwjgl.sdl.SDLScancode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class HudRendererLib {
    public static final String MOD_ID = "hudrendererlib";
    public static final String MOD_NAME = "HudRendererLib";
    public static final int OPAQUE_ALPHA = 0xFF_00_00_00;
    public static final int DEFAULT_TEXT_COLOUR = 0xffffff;

    public static final int MAX_OPACITY_PERCENT = 100;
    public static final int DEFAULT_BACKDROP_OPACITY_PERCENT = 40;
    private static final int OPAQUE = 255;
    private static final int RGB_MASK = 0xFFFFFF;

    public static final int DEFAULT_SCREEN_MARGIN = 5;
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
    public static final KeyMapping.Category KEY_CATEGORY =
            KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MOD_ID, "keys"));
    private static final Map<String, KeyMapping.Category> KEY_CATEGORIES = new HashMap<>();
    private static final List<BooleanSupplier> VANILLA_STATUS_EFFECTS_HIDERS =
            new CopyOnWriteArrayList<>();
    private static volatile IHudRendererPlatform platform;

    public static synchronized void initialize(final IHudRendererPlatform loaderPlatform) {
        final IHudRendererPlatform requestedPlatform =
                Objects.requireNonNull(loaderPlatform, "loaderPlatform");
        if (platform != null) {
            if (platform.getClass() == requestedPlatform.getClass()) {
                return;
            }
            throw new IllegalStateException(
                    "HudRendererLib is already initialized with " + platform.getClass().getName());
        }
        platform = requestedPlatform;

        LOGGER.info(MOD_NAME + " initialising...");

        AutoConfig.register(
                HudRendererLibConfig.class, RepairingSerializer.wrap(GsonConfigSerializer::new));

        ModCommands.initialize();
        registerConfigCommand(HudRendererLibConfig.class, MOD_ID);

        ModKeys.initialize();
        registerConfigKey(
                HudRendererLibConfig.class, SDLScancode.SDL_SCANCODE_KP_ENTER, MOD_ID, MOD_NAME);

        LOGGER.info(MOD_NAME + " initialized.");
    }

    public static IHudRendererPlatform platform() {
        final IHudRendererPlatform initializedPlatform = platform;
        if (initializedPlatform == null) {
            throw new IllegalStateException("HudRendererLib is not initialized");
        }
        return initializedPlatform;
    }

    @SuppressWarnings("unused")
    public static <T extends ConfigData> void register(
            final Class<T> configClass, final ConfigSerializer.Factory<T> serializerFactory) {
        AutoConfig.register(configClass, RepairingSerializer.wrap(serializerFactory));
        ConfigUtils.addConfigClass(configClass);
        LineSettingsGui.register(configClass);

        AutoConfig.getConfigHolder(configClass).registerSaveListener(ConfigUtils::onSave);
    }

    @SuppressWarnings("unused")
    public static void registerConfigCommand(
            final Class<? extends ConfigData> configClass, final String modId) {
        platform()
                .registerClientCommand(
                        modId + "config", client -> ScreenUtils.openConfig(client, configClass));
    }

    /**
     * Registers a key that opens {@code configClass}'s config screen, grouped under the mod's own
     * key category (see {@link #getKeyCategory(String)}). The mod provides the translations {@code
     * key.<modId>.openConfig} and {@code key.category.<modId>.keys}.
     *
     * @param keycode the default key as an SDL3 scancode ({@code org.lwjgl.sdl.SDLScancode}), the
     *     key codes Minecraft uses since 26.3
     */
    @SuppressWarnings("unused")
    public static void registerConfigKey(
            final Class<? extends ConfigData> configClass,
            final int keycode,
            final String modId,
            final String modName) {
        final KeyMapping keyMapping =
                new KeyMapping(
                        "key.%s.openConfig".formatted(modId),
                        InputConstants.Type.KEYBOARD,
                        keycode,
                        getKeyCategory(modId));
        platform().registerKeyMapping(keyMapping);
        ModKeys.OPEN_CONFIG_KEY_MAP.put(keyMapping, configClass);
    }

    /**
     * The key category {@code <modId>:keys}, created and registered on first use, so that a mod's
     * config key and any keys the mod registers itself appear together in the controls screen. Its
     * title is the translation {@code key.category.<modId>.keys}.
     */
    public static synchronized KeyMapping.Category getKeyCategory(final String modId) {
        if (modId.equals(MOD_ID)) {
            return KEY_CATEGORY;
        }

        return KEY_CATEGORIES.computeIfAbsent(
                modId,
                id -> {
                    final KeyMapping.Category category =
                            KeyMapping.Category.register(
                                    Identifier.fromNamespaceAndPath(id, "keys"));
                    platform().registerKeyCategory(category);
                    return category;
                });
    }

    /**
     * Registers {@code coreHudElement}, drawn next to the vanilla layer named by its {@link
     * ICoreHudElement#getLayerInfo()}.
     *
     * @throws IllegalArgumentException if the element's layer info names no vanilla HUD layer
     */
    @SuppressWarnings("unused")
    public static synchronized void registerHudElement(
            final ICoreHudElement<? extends ICoreSettingsContainer> coreHudElement) {
        final LayerInfo layerInfo;
        try {
            layerInfo = coreHudElement.getLayerInfo();
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(
                    "HUD element %s has an invalid anchor: %s"
                            .formatted(coreHudElement.getClass().getName(), e.getMessage()),
                    e);
        }
        final Identifier layerId =
                Identifier.fromNamespaceAndPath(
                        MOD_ID, "hud-layer-%d".formatted(HudRenderer.REGISTERED_ELEMENTS.size()));

        platform()
                .registerHudElement(layerInfo.layer(), layerInfo.before(), layerId, coreHudElement);
        HudRenderer.REGISTERED_ELEMENTS.add(coreHudElement);
    }

    /**
     * Asks for the game's status effect icons in the top right of the HUD to be hidden whenever
     * {@code hider} returns {@code true}, e.g. while a mod draws its own status effect list.
     */
    @SuppressWarnings("unused")
    public static void registerVanillaStatusEffectsHider(final BooleanSupplier hider) {
        VANILLA_STATUS_EFFECTS_HIDERS.add(Objects.requireNonNull(hider, "hider"));
    }

    /**
     * Whether the game's status effect icons are hidden: Show Vanilla Status Effects is off, or a
     * registered hider asks for it.
     */
    public static boolean shouldHideVanillaStatusEffects() {
        if (!ConfigUtils.getConfig().showVanillaStatusEffects) {
            return true;
        }
        for (BooleanSupplier hider : VANILLA_STATUS_EFFECTS_HIDERS) {
            if (hider.getAsBoolean()) {
                return true;
            }
        }
        return false;
    }

    public static int getPadding(final CoreSettings coreSettings) {
        if (coreSettings.elementOverrides.padding.enabled) {
            return coreSettings.elementOverrides.padding.value;
        } else {
            return ConfigUtils.getConfig().elementPadding;
        }
    }

    public static int getMaxWidth(final CoreSettings coreSettings) {
        if (coreSettings.elementOverrides.maxWidth.enabled) {
            return coreSettings.elementOverrides.maxWidth.value;
        } else {
            return ConfigUtils.getConfig().maxElementWidth;
        }
    }

    public static EnumTextStyle getTextStyle(final CoreSettings coreSettings) {
        final EnumTextStyle global = ConfigUtils.getConfig().textStyle;
        final EnumTextStyleOverride style = coreSettings.elementOverrides.textStyle;
        return style == null ? global : style.or(global);
    }

    /** Whether the element's text style has the game's shadow. */
    public static boolean getTextShadows(final CoreSettings coreSettings) {
        return getTextStyle(coreSettings) != EnumTextStyle.OUTLINE;
    }

    public static int getTextColour(final CoreSettings coreSettings) {
        if (coreSettings.elementOverrides.textColour.enabled) {
            return opaque(coreSettings.elementOverrides.textColour.value);
        } else {
            return opaque(ConfigUtils.getConfig().textColour);
        }
    }

    private static int opaque(final int colour) {
        return OPAQUE_ALPHA | (colour & RGB_MASK);
    }

    public static EnumNumberSpacing getNumberSpacing(final CoreSettings coreSettings) {
        final EnumNumberSpacing global = ConfigUtils.getConfig().numberSpacing;
        final EnumNumberSpacingOverride spacing = coreSettings.elementOverrides.numberSpacing;
        return spacing == null ? global : spacing.or(global);
    }

    /** Never Automatic, but the side that it stands for. */
    public static EnumTextAlignment getTextAlignment(final CoreSettings coreSettings) {
        final EnumTextAlignment global = ConfigUtils.getConfig().textAlignment;
        final EnumTextAlignmentOverride alignment = coreSettings.elementOverrides.textAlignment;
        return (alignment == null ? global : alignment.or(global))
                .in(coreSettings.drawnAnchor(), coreSettings.listsNamesAndValues);
    }

    /** From 0, which is also the value without a backdrop, to 255. */
    public static int getOpacity(final CoreSettings coreSettings) {
        if (getTextStyle(coreSettings) != EnumTextStyle.BACKDROP) {
            return 0;
        }
        return opacityOf(
                coreSettings.elementOverrides.backdropOpacity.enabled
                        ? coreSettings.elementOverrides.backdropOpacity.value
                        : ConfigUtils.getConfig().backdropOpacity);
    }

    /** The alpha from 0 to 255 for an opacity in percent. */
    public static int opacityOf(final int percent) {
        return Math.round(
                Math.clamp(percent, 0, MAX_OPACITY_PERCENT) * OPAQUE / (float) MAX_OPACITY_PERCENT);
    }
}
