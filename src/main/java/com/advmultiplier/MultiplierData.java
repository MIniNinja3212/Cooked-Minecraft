package com.advmultiplier;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Per-world, per-player progress: how many advancements each player has earned. */
public class MultiplierData extends SavedData {
    public static final int MAX_MULTIPLIER = 1024;
    public static final int ADVANCEMENTS_PER_DOUBLE = 2;
    private static final String NAME = "advmultiplier_players";

    private final Map<UUID, Integer> counts = new HashMap<>();

    public static MultiplierData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(MultiplierData::new, MultiplierData::load, null), NAME);
    }

    private static MultiplierData load(CompoundTag tag, HolderLookup.Provider registries) {
        MultiplierData data = new MultiplierData();
        CompoundTag players = tag.getCompound("players");
        for (String key : players.getAllKeys()) {
            try {
                data.counts.put(UUID.fromString(key), players.getInt(key));
            } catch (IllegalArgumentException ignored) {
            }
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        CompoundTag players = new CompoundTag();
        counts.forEach((id, c) -> players.putInt(id.toString(), c));
        tag.put("players", players);
        return tag;
    }

    public int getCount(UUID player) {
        return counts.getOrDefault(player, 0);
    }

    public void addAdvancement(UUID player) {
        counts.merge(player, 1, Integer::sum);
        setDirty();
    }

    /** Starts at 1, doubles every 2 advancements, capped at 1024. */
    public int multiplier(UUID player) {
        int exp = Math.min(getCount(player) / ADVANCEMENTS_PER_DOUBLE, 10);
        return Math.min(MAX_MULTIPLIER, 1 << exp);
    }
}
