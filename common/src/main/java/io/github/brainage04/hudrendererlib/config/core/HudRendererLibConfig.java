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

    @ConfigEntry.BoundedDiscrete(min = 1, max = 255)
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

    /** Text Style turns the backdrop off, so an opacity of 0 is no choice. It was the default. */
    @Override
    public void validatePostLoad() {
        if (this.backdropOpacity <= 0) {
            this.backdropOpacity = HudRendererLib.DEFAULT_BACKDROP_OPACITY;
        }
    }
}
