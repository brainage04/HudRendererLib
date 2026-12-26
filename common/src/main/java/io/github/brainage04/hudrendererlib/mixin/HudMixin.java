package io.github.brainage04.hudrendererlib.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import io.github.brainage04.hudrendererlib.HudRendererLib;
import io.github.brainage04.hudrendererlib.hud.core.HudRenderer;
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
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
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

    // Hud.java:823-829 and 861-868 (26.3): icons of 9 pixels, each 8 after the last
    @Unique private static final int hudrendererlib$STATUS_ICONS = 10;
    @Unique private static final int hudrendererlib$STATUS_ICON = 9;
    @Unique private static final int hudrendererlib$STATUS_ROW = 10;
    @Unique private static final int hudrendererlib$STATUS_WIDTH = 81;

    // Hud.java:866-872 and 980-982 (26.3): up two for regeneration, and down or both ways by one
    @Unique private static final int hudrendererlib$HEART_JUMP = 2;

    @Unique private boolean hudrendererlib$asksForTarget;

    @Shadow
    private void extractCrosshair(
            final GuiGraphicsExtractor graphics, final DeltaTracker deltaTracker) {}

    /**
     * The game shows the ready icon when a charged weapon with a cooldown can hit the target (26.3
     * Hud.java:449-461). This lets it draw the crosshair where nothing is shown, as if the weapon
     * were charged. The bar alone moves nothing, as it only covers the padding of a box.
     */
    @Unique
    private void hudrendererlib$askForTarget(final DeltaTracker deltaTracker) {
        this.hudrendererlib$asksForTarget = true;
        this.extractCrosshair(HudRenderer.unseen(), deltaTracker);
        this.hudrendererlib$asksForTarget = false;
    }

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
        if (Minecraft.getInstance().player != null) {
            this.hudrendererlib$askForTarget(deltaTracker);
        }
        VanillaHud.startFrame();
    }

    @ModifyExpressionValue(
            method = "extractCrosshair",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/player/LocalPlayer;getAttackStrengthScale(F)F"))
    private float extractCrosshair$charge(final float charge) {
        return this.hudrendererlib$asksForTarget ? 1 : charge;
    }

    @ModifyArg(
            method = "extractCrosshair",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIII)V",
                            ordinal = 1),
            index = 2)
    private int extractCrosshair$readyIcon(
            final RenderPipeline pipeline,
            final Identifier sprite,
            final int x,
            final int y,
            final int width,
            final int height) {
        if (this.hudrendererlib$asksForTarget) {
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

    @Inject(method = "extractArmor", at = @At("HEAD"))
    private static void extractArmor$head(
            final GuiGraphicsExtractor graphics,
            final Player player,
            final int bottomRow,
            final int healthRows,
            final int rowHeight,
            final int left,
            final CallbackInfo ci) {
        if (player.getArmorValue() > 0) {
            // Hud.java:823 (26.3)
            final int top = bottomRow - (healthRows - 1) * rowHeight - hudrendererlib$STATUS_ROW;
            hudrendererlib$addStatusRow(left, top, top);
        }
    }

    /** With the two pixels that a heart jumps, so that elements next to it keep still. */
    @Inject(method = "extractHearts", at = @At("HEAD"))
    private void extractHearts$head(
            final GuiGraphicsExtractor graphics,
            final Player player,
            final int left,
            final int bottomRow,
            final int rowHeight,
            final int offsetHeart,
            final float maxHealth,
            final int currentHealth,
            final int oldHealth,
            final int absorption,
            final boolean blinks,
            final CallbackInfo ci) {
        final int hearts = Mth.ceil(maxHealth / 2.0) + Mth.ceil(absorption / 2.0);
        final int rowsAbove = (hearts - 1) / hudrendererlib$STATUS_ICONS;
        hudrendererlib$addStatusRow(
                left, bottomRow - rowsAbove * rowHeight - hudrendererlib$HEART_JUMP, bottomRow + 1);
    }

    @Inject(method = "extractFood", at = @At("HEAD"))
    private void extractFood$head(
            final GuiGraphicsExtractor graphics,
            final Player player,
            final int row,
            final int right,
            final CallbackInfo ci) {
        hudrendererlib$addStatusRow(right - hudrendererlib$STATUS_WIDTH, row - 1, row + 1);
    }

    @Unique
    private static void hudrendererlib$addStatusRow(
            final int left, final int topRow, final int bottomRow) {
        VanillaHud.addStatus(
                left,
                topRow,
                left + hudrendererlib$STATUS_WIDTH,
                bottomRow + hudrendererlib$STATUS_ICON);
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
