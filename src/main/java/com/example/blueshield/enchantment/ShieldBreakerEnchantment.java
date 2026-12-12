package com.example.blueshield.enchantment;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentCategory;

/**
 * Shield Breaker: weapon hit removes {@code level} points from the target player's current shield.
 * Works with melee weapons, vanilla bows/crossbows and (through the TACZ compatibility listener)
 * TACZ guns.
 */
public class ShieldBreakerEnchantment extends Enchantment {

    public ShieldBreakerEnchantment() {
        super(Rarity.UNCOMMON, EnchantmentCategory.BREAKABLE,
                new EquipmentSlot[]{EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND});
    }

    @Override
    public int getMaxLevel() {
        return 10;
    }

    @Override
    public int getMinCost(int level) {
        // Level 1: 5, level 4: 29 (possible at a full table), level 10: 77 (never offered).
        return 5 + (level - 1) * 8;
    }

    @Override
    public int getMaxCost(int level) {
        return getMinCost(level) + 25;
    }

    @Override
    public boolean canEnchant(ItemStack stack) {
        Item item = stack.getItem();
        if (item instanceof ArmorItem || stack.is(Items.SHIELD)) {
            return false;
        }
        // Any damageable weapon (vanilla or modded), plus TACZ guns that may not use durability.
        return stack.isDamageableItem() || item.getClass().getName().startsWith("com.tacz.");
    }
}
