package io.github.brainage04.hudrendererlib.gametest;

import io.github.brainage04.hudrendererlib.HudRendererLib;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.listener.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(
        modid = HudRendererLib.MOD_ID,
        value = Dist.CLIENT,
        bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class HudRendererLibForgeClientGameTest {
    private static final AtomicLong TICKS = new AtomicLong();
    private static boolean worldRequested;
    private static boolean started;

    private HudRendererLibForgeClientGameTest() {}

    @SubscribeEvent
    public static void tick(final TickEvent.ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("minecraftmodconventions.forgeClientGameTest")) {
            return;
        }
        TICKS.incrementAndGet();
        final Minecraft client = Minecraft.getInstance();
        try {
            if (!worldRequested && client.gui.screen() != null) {
                worldRequested = true;
                final LevelSettings settings =
                        new LevelSettings(
                                "HudRendererLib GameTest",
                                GameType.CREATIVE,
                                new LevelSettings.DifficultySettings(
                                        Difficulty.PEACEFUL, false, false),
                                true,
                                WorldDataConfiguration.DEFAULT);
                client.createWorldOpenFlows()
                        .createFreshLevel(
                                "hudrendererlib-client-gametest",
                                settings,
                                new WorldOptions(0L, false, false),
                                registries ->
                                        registries
                                                .lookupOrThrow(Registries.WORLD_PRESET)
                                                .getOrThrow(WorldPresets.FLAT)
                                                .value()
                                                .createWorldDimensions(),
                                client.gui.screen());
            }
            if (!started
                    && client.player != null
                    && client.level != null
                    && client.gui.screen() == null) {
                started = true;
                Thread.ofVirtual().name("hudrendererlib-client-gametest").start(() -> run(client));
            }
        } catch (Throwable failure) {
            fail(failure);
        }
    }

    private static void run(final Minecraft client) {
        try {
            HudClientScenarios.run(
                    new HudClientScenarios.IDriver() {
                        @Override
                        public void onClient(final Consumer<Minecraft> action) {
                            final CompletableFuture<Void> completed = new CompletableFuture<>();
                            client.execute(
                                    () -> {
                                        try {
                                            action.accept(client);
                                            completed.complete(null);
                                        } catch (Throwable failure) {
                                            completed.completeExceptionally(failure);
                                        }
                                    });
                            try {
                                completed.get(30, TimeUnit.SECONDS);
                            } catch (Exception failure) {
                                throw new AssertionError("Client action failed", failure);
                            }
                        }

                        @Override
                        public void waitTicks(final int ticks) {
                            final long target = TICKS.get() + ticks;
                            final long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(30);
                            while (TICKS.get() < target) {
                                if (System.nanoTime() >= deadline) {
                                    throw new AssertionError("Client ticks stalled");
                                }
                                try {
                                    Thread.sleep(5);
                                } catch (InterruptedException failure) {
                                    Thread.currentThread().interrupt();
                                    throw new AssertionError("Client test interrupted", failure);
                                }
                            }
                        }
                    });
            HudRendererLib.LOGGER.info("FORGE_CLIENT_GAMETEST_PASS");
            client.execute(client::stop);
        } catch (Throwable failure) {
            fail(failure);
        }
    }

    private static void fail(final Throwable failure) {
        HudRendererLib.LOGGER.error("HUD_FORGE_CLIENT_GAMETEST_FAIL", failure);
        System.exit(1);
    }
}
