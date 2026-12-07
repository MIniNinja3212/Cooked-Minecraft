package com.advmultiplier;

import net.minecraft.advancements.Advancement;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent;
import net.neoforged.neoforge.event.entity.player.AdvancementEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.block.BlockDropsEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@EventBusSubscriber(modid = AdvancementMultiplierMod.MOD_ID)
public class ModEvents {
    private static final int MAX_LEVEL = 255;            // Minecraft 1.21.1 hard limit per enchantment
    private static final int DROP_LIFETIME_TICKS = 200;  // 10 seconds
    private static final long MAX_XP = 1_000_000L;

    // ---------- Advancements ----------

    @SubscribeEvent
    public static void onAdvancement(AdvancementEvent.AdvancementEarnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;

        Advancement adv = event.getAdvancement().value();
        // Ignore recipe unlocks (no display) and the automatic root tab advancements
        if (adv.display().isEmpty() || adv.parent().isEmpty()) return;

        MultiplierData data = MultiplierData.get(player.getServer());
        int before = data.multiplier(player.getUUID());
        data.addAdvancement(player.getUUID());
        int after = data.multiplier(player.getUUID());

        if (after != before) {
            player.sendSystemMessage(Component.literal("Your multiplier is now x" + after + "!"));
        }
        MultiplierDisplay.update(player);
    }

    // ---------- Multiplier display ----------

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) MultiplierDisplay.show(p);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) MultiplierDisplay.hide(p);
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) MultiplierDisplay.show(p);
    }

    @SubscribeEvent
    public static void onDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) MultiplierDisplay.show(p);
    }

    // ---------- Mob XP ----------

    @SubscribeEvent
    public static void onXp(LivingExperienceDropEvent event) {
        if (event.getEntity() instanceof Player) return;
        if (!(event.getAttackingPlayer() instanceof ServerPlayer player)) return;

        int mult = MultiplierData.get(player.getServer()).multiplier(player.getUUID());
        long xp = (long) event.getDroppedExperience() * mult;
        event.setDroppedExperience((int) Math.min(xp, MAX_XP));
    }

    // ---------- Drops despawn after 10 seconds ----------

    @SubscribeEvent
    public static void onBlockDrops(BlockDropsEvent event) {
        for (ItemEntity drop : event.getDrops()) {
            drop.lifespan = DROP_LIFETIME_TICKS;
        }
    }

    @SubscribeEvent
    public static void onMobDrops(LivingDropsEvent event) {
        if (event.getEntity() instanceof Player) return; // never delete a dead player's gear
        for (ItemEntity drop : event.getDrops()) {
            drop.lifespan = DROP_LIFETIME_TICKS;
        }
    }

    // ---------- Eating enchants ----------

    @SubscribeEvent
    public static void onEat(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (!event.getItem().has(DataComponents.FOOD)) return;

        int level = Math.min(MAX_LEVEL, MultiplierData.get(player.getServer()).multiplier(player.getUUID()));
        if (level <= 0) return;

        // Pick a random non-empty inventory slot (main, armor, offhand)
        Inventory inv = player.getInventory();
        List<ItemStack> candidates = new ArrayList<>();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (!s.isEmpty()) candidates.add(s);
        }
        if (candidates.isEmpty()) return;
        ItemStack target = candidates.get(player.getRandom().nextInt(candidates.size()));

        // Pick a random enchantment from the registry (including modded ones)
        Registry<Enchantment> registry = player.level().registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        Optional<? extends Holder<Enchantment>> random = registry.getRandom(player.getRandom());
        if (random.isEmpty()) return;
        Holder<Enchantment> enchantment = random.get();

        DataComponentType<ItemEnchantments> type =
                target.is(Items.ENCHANTED_BOOK) ? DataComponents.STORED_ENCHANTMENTS : DataComponents.ENCHANTMENTS;
        ItemEnchantments.Mutable mutable =
                new ItemEnchantments.Mutable(target.getOrDefault(type, ItemEnchantments.EMPTY));
        int newLevel = Math.min(MAX_LEVEL, mutable.getLevel(enchantment) + level);
        mutable.set(enchantment, newLevel);
        target.set(type, mutable.toImmutable());

        player.displayClientMessage(
                Component.literal("Enchanted ").append(target.getHoverName()).append(": ")
                        .append(enchantment.value().description().copy()).append(" " + newLevel),
                true);
    }
}
