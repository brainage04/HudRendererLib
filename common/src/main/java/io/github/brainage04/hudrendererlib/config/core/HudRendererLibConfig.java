package io.github.brainage04.hudrendererlib.config.core;

import com.google.gson.annotations.SerializedName;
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
    @ConfigEntry.Gui.Tooltip() public EnumTextStyle textStyle = EnumTextStyle.BACKDROP;
    @ConfigEntry.ColorPicker public int textColour = HudRendererLib.DEFAULT_TEXT_COLOUR;

    // files from 2.0.x hold backdropOpacity, mostly its default of 0, which would hide the backdrop
    @SerializedName("textBackdropOpacity")
    @ConfigEntry.BoundedDiscrete(min = 0, max = 255)
    public int backdropOpacity = HudRendererLib.DEFAULT_BACKDROP_OPACITY;

    @ConfigEntry.Gui.Tooltip() public EnumNumberSpacing numberSpacing = EnumNumberSpacing.OFF;
    @ConfigEntry.Gui.Tooltip() public EnumTextAlignment textAlignment = EnumTextAlignment.AUTOMATIC;

    @ConfigEntry.Gui.Tooltip() public boolean showVanillaStatusEffects = true;

    // the name in the config files of 1.1.1
    @SerializedName(
            value = "avoidVanillaHud",
            alternate = "adjustTopRightElementsWithStatusEffects")
    @ConfigEntry.Gui.Tooltip()
    public boolean avoidVanillaHud = true;
}
