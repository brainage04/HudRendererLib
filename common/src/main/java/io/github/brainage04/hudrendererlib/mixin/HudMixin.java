package io.github.brainage04.hudrendererlib.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import com.llamalad7.mixinextras.sugar.ref.LocalFloatRef;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import io.github.brainage04.hudrendererlib.HudRendererLib;
import io.github.brainage04.hudrendererlib.hud.core.VanillaHud;
import io.github.brainage04.hudrendererlib.util.ConfigUtils;
import net.minecraft.client.AttackIndicatorStatus;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Hud.class)
public class HudMixin {
    // Hud.java:615-624 (26.3): where the attack indicator is, from the middle and the bottom
    @Unique private static final int hudrendererlib$INDICATOR_LEFT = 113;
    @Unique private static final int hudrendererlib$INDICATOR_RIGHT = 97;
    @Unique private static final int hudrendererlib$INDICATOR_BOTTOM = 20;
    @Unique private static final int hudrendererlib$INDICATOR_SIZE = 18;

    /** The rows of the 16 in crosshair_attack_indicator_full.png that are not empty (26.3). */
    @Unique private static final int hudrendererlib$READY_ICON_ROWS = 7;

    @Unique
    private static final String hudrendererlib$BLIT_SPRITE =
            "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIII)V";

    @Inject(method = "extractEffects", at = @At("HEAD"), cancellable = true)
    private void extractEffects$head(
            final GuiGraphicsExtractor graphics,
            final DeltaTracker deltaTracker,
            final CallbackInfo ci) {
        if (HudRendererLib.shouldHideVanillaStatusEffects()) {
            ci.cancel();
        }
    }

    @Inject(method = "extractRenderState", at = @At("HEAD"))
    private void extractRenderState$head(
            final GuiGraphicsExtractor graphics,
            final DeltaTracker deltaTracker,
            final CallbackInfo ci) {
        VanillaHud.startFrame();
    }

    /**
     * The game only finds out whether the weapon can hit the target once it is charged (26.3
     * Hud.java:449-456). It gets a full charge here, and {@link #extractCrosshair$target} takes
     * that back before anything is drawn with it.
     */
    @ModifyExpressionValue(
            method = "extractCrosshair",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/player/LocalPlayer;getAttackStrengthScale(F)F"))
    private float extractCrosshair$charge(
            final float charge, @Share("charge") final LocalFloatRef realCharge) {
        realCharge.set(charge);
        return 1;
    }

    @Inject(
            method = "extractCrosshair",
            at =
                    @At(
                            value = "INVOKE",
                            target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;guiHeight()I",
                            ordinal = 1))
    private void extractCrosshair$target(
            final GuiGraphicsExtractor graphics,
            final DeltaTracker deltaTracker,
            final CallbackInfo ci,
            @Local final LocalFloatRef charge,
            @Local final LocalBooleanRef showsReadyIcon,
            @Share("charge") final LocalFloatRef realCharge,
            @Share("canHit") final LocalBooleanRef canHit) {
        canHit.set(showsReadyIcon.get());
        charge.set(realCharge.get());
        showsReadyIcon.set(canHit.get() && realCharge.get() >= 1);
    }

    /**
     * The ready icon or the bar. Without a target nothing moves for the bar, which shows after
     * every attack: it only covers the padding of a box below the crosshair.
     */
    @ModifyArg(
            method = "extractCrosshair",
            at = {
                @At(value = "INVOKE", target = hudrendererlib$BLIT_SPRITE, ordinal = 1),
                @At(value = "INVOKE", target = hudrendererlib$BLIT_SPRITE, ordinal = 2)
            },
            index = 2)
    private int extractCrosshair$indicator(
            final RenderPipeline pipeline,
            final Identifier sprite,
            final int x,
            final int y,
            final int width,
            final int height,
            @Share("canHit") final LocalBooleanRef canHit) {
        if (canHit.get()) {
            VanillaHud.addCrosshairIndicator(
                    x,
                    y,
                    x + width,
                    y + hudrendererlib$READY_ICON_ROWS + ConfigUtils.getConfig().screenMargin);
        }
        return x;
    }

    @ModifyArg(
            method = "extractEffects",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIII)V"),
            index = 2)
    private int extractEffects$background(
            final RenderPipeline pipeline,
            final Identifier sprite,
            final int x,
            final int y,
            final int width,
            final int height) {
        VanillaHud.addEffect(x, y, x + width, y + height);
        return x;
    }

    /** The attack indicator comes and goes with every attack, so its place is always taken. */
    @Inject(method = "extractItemHotbar", at = @At("HEAD"))
    private void extractItemHotbar$head(
            final GuiGraphicsExtractor graphics,
            final DeltaTracker deltaTracker,
            final CallbackInfo ci) {
        final Options options = Minecraft.getInstance().options;
        if (options.attackIndicator().get() == AttackIndicatorStatus.HOTBAR) {
            final int middle = graphics.guiWidth() / 2;
            final int left =
                    options.mainHand().get() == HumanoidArm.LEFT
                            ? middle - hudrendererlib$INDICATOR_LEFT
                            : middle + hudrendererlib$INDICATOR_RIGHT;
            final int top = graphics.guiHeight() - hudrendererlib$INDICATOR_BOTTOM;
            VanillaHud.add(
                    VanillaHud.EnumRegion.HOTBAR,
                    left,
                    top,
                    left + hudrendererlib$INDICATOR_SIZE,
                    top + hudrendererlib$INDICATOR_SIZE);
        }
    }

    /** The bar, the selected slot and the off-hand slot. */
    @ModifyArg(
            method = "extractItemHotbar",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIII)V"),
            index = 2)
    private int extractItemHotbar$slots(
            final RenderPipeline pipeline,
            final Identifier sprite,
            final int x,
            final int y,
            final int width,
            final int height) {
        VanillaHud.add(VanillaHud.EnumRegion.HOTBAR, x, y, x + width, y + height);
        return x;
    }

    @ModifyArg(
            method = "displayScoreboardSidebar",
            at =
                    @At(
                            value = "INVOKE",
                            target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;fill(IIIII)V"),
            index = 0)
    private int displayScoreboardSidebar$background(
            final int left, final int top, final int right, final int bottom, final int colour) {
        VanillaHud.add(VanillaHud.EnumRegion.SCOREBOARD, left, top, right, bottom);
        return left;
    }

    @ModifyArg(
            method = "extractDemoOverlay",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/gui/GuiGraphicsExtractor;textWithBackdrop(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIII)V"),
            index = 2)
    private int extractDemoOverlay$text(
            final Font font,
            final Component text,
            final int x,
            final int y,
            final int width,
            final int colour) {
        VanillaHud.add(VanillaHud.EnumRegion.DEMO_TIME, x, y, x + width, y + font.lineHeight);
        return x;
    }
}
