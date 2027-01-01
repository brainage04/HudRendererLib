package io.github.brainage04.hudrendererlib.keys;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.brainage04.hudrendererlib.HudRendererLib;
import io.github.brainage04.hudrendererlib.util.ScreenUtils;
import java.util.HashMap;
import java.util.Map;
import me.shedaniel.autoconfig.ConfigData;
import net.minecraft.client.KeyMapping;
import org.lwjgl.sdl.SDLScancode;

public class ModKeys {
    public static final Map<KeyMapping, Class<? extends ConfigData>> OPEN_CONFIG_KEY_MAP =
            new HashMap<>();
    public static final KeyMapping OPEN_ELEMENT_EDITOR =
            new KeyMapping(
                    "key.%s.openElementEditor".formatted(HudRendererLib.MOD_ID),
                    InputConstants.Type.KEYBOARD,
                    SDLScancode.SDL_SCANCODE_KP_PLUS,
                    HudRendererLib.KEY_CATEGORY);

    public static void initialize() {
        HudRendererLib.platform().registerKeyCategory(HudRendererLib.KEY_CATEGORY);
        HudRendererLib.platform().registerKeyMapping(OPEN_ELEMENT_EDITOR);
        HudRendererLib.platform()
                .registerEndClientTick(
                        client -> {
                            for (KeyMapping key : OPEN_CONFIG_KEY_MAP.keySet()) {
                                if (key.consumeClick()) {
                                    ScreenUtils.openConfig(client, OPEN_CONFIG_KEY_MAP.get(key));
                                }
                            }

                            if (OPEN_ELEMENT_EDITOR.consumeClick()) {
                                ScreenUtils.openElementEditor(client);
                            }
                        });
    }
}
