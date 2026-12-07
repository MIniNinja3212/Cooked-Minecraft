package com.advmultiplier;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;

/** Multiplies block and mob drops by the multiplier of the player who caused them. */
public class MultiplyDropsModifier extends LootModifier {
    public static final MapCodec<MultiplyDropsModifier> CODEC = RecordCodecBuilder.mapCodec(inst ->
            codecStart(inst).apply(inst, MultiplyDropsModifier::new));

    /** Safety: at most this many full stacks come out of one original drop (prevents lag). */
    private static final int MAX_STACKS_PER_DROP = 64;

    public MultiplyDropsModifier(LootItemCondition[] conditions) {
        super(conditions);
    }

    private static Player findPlayer(LootContext context) {
        Entity e = context.getParamOrNull(LootContextParams.LAST_DAMAGE_PLAYER);
        if (e == null) e = context.getParamOrNull(LootContextParams.ATTACKING_ENTITY);
        if (e == null) e = context.getParamOrNull(LootContextParams.THIS_ENTITY);
        return e instanceof Player p ? p : null;
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> generatedLoot, LootContext context) {
        ResourceLocation table = context.getQueriedLootTableId();
        String path = table.getPath();
        if (!path.startsWith("blocks/") && !path.startsWith("entities/")) {
            return generatedLoot;
        }

        Player player = findPlayer(context);
        if (player == null) {
            return generatedLoot; // no player involved (leaf decay, TNT, etc.): normal drops
        }

        int multiplier = MultiplierData.get(context.getLevel().getServer()).multiplier(player.getUUID());
        if (multiplier <= 1) {
            return generatedLoot;
        }

        ObjectArrayList<ItemStack> result = new ObjectArrayList<>();
        for (ItemStack stack : generatedLoot) {
            if (stack.isEmpty()) continue;
            int max = stack.getMaxStackSize();
            long total = Math.min((long) stack.getCount() * multiplier, (long) max * MAX_STACKS_PER_DROP);
            while (total > 0) {
                int n = (int) Math.min(total, max);
                result.add(stack.copyWithCount(n));
                total -= n;
            }
        }
        return result;
    }

    @Override
    public MapCodec<? extends IGlobalLootModifier> codec() {
        return CODEC;
    }
}
