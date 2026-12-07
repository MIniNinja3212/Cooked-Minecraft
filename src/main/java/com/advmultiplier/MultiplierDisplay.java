package com.advmultiplier;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** A boss bar at the top of the screen showing each player's own multiplier. */
public class MultiplierDisplay {
    private static final Map<UUID, ServerBossEvent> BARS = new HashMap<>();

    /** Create (if needed), refresh and (re)send the bar to the player. */
    public static void show(ServerPlayer player) {
        ServerBossEvent bar = BARS.computeIfAbsent(player.getUUID(), id ->
                new ServerBossEvent(Component.empty(), BossEvent.BossBarColor.GREEN, BossEvent.BossBarOverlay.PROGRESS));
        refresh(player, bar);
        bar.removeAllPlayers();
        bar.addPlayer(player);
    }

    public static void update(ServerPlayer player) {
        ServerBossEvent bar = BARS.get(player.getUUID());
        if (bar == null) {
            show(player);
        } else {
            refresh(player, bar);
        }
    }

    public static void hide(ServerPlayer player) {
        ServerBossEvent bar = BARS.remove(player.getUUID());
        if (bar != null) bar.removeAllPlayers();
    }

    private static void refresh(ServerPlayer player, ServerBossEvent bar) {
        MultiplierData data = MultiplierData.get(player.getServer());
        int count = data.getCount(player.getUUID());
        int mult = data.multiplier(player.getUUID());
        boolean max = mult >= MultiplierData.MAX_MULTIPLIER;

        String next = max ? " (MAX)" : " (" + (MultiplierData.ADVANCEMENTS_PER_DOUBLE
                - count % MultiplierData.ADVANCEMENTS_PER_DOUBLE) + " more to double)";
        bar.setName(Component.literal("Multiplier x" + mult + "  |  Advancements: " + count + next));
        bar.setProgress(max ? 1.0f
                : (count % MultiplierData.ADVANCEMENTS_PER_DOUBLE) / (float) MultiplierData.ADVANCEMENTS_PER_DOUBLE);
    }
}
