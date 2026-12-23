package io.github.brainage04.hudrendererlib.config.core;

import io.github.brainage04.hudrendererlib.HudRendererLib;
import me.shedaniel.autoconfig.ConfigData;
import me.shedaniel.autoconfig.annotation.Config;
import me.shedaniel.autoconfig.annotation.ConfigEntry;

@SuppressWarnings("CanBeFinal")
@Config(name = HudRendererLib.MOD_ID)
public class HudRendererLibConfig implements ConfigData {
    public int screenMargin = HudRendererLib.DEFAULT_SCREEN_MARGIN;

    public int elementPadding = 2;
    public int maxElementWidth = 0;
    public boolean textShadows = true;
    @ConfigEntry.ColorPicker public int textColour = HudRendererLib.DEFAULT_TEXT_COLOUR;

    @ConfigEntry.BoundedDiscrete(min = 0, max = 255)
    public int backdropOpacity = 0;

    @ConfigEntry.Gui.Tooltip() public EnumNumberSpacing numberSpacing = EnumNumberSpacing.OFF;
    @ConfigEntry.Gui.Tooltip() public EnumTextAlignment textAlignment = EnumTextAlignment.EDGES;

    @ConfigEntry.Gui.Tooltip() public boolean showVanillaStatusEffects = true;
    @ConfigEntry.Gui.Tooltip() public boolean adjustTopRightElementsWithStatusEffects = true;
    public int adjustTopRightElementsWithStatusEffectsAmount =
            HudRendererLib.DEFAULT_STATUS_EFFECT_ADJUSTMENT;
}
