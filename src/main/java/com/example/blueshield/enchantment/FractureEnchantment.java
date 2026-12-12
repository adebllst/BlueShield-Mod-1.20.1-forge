package com.example.blueshield.enchantment;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentCategory;

/**
 * Fracture: weapon hit adds Fracture points to the target. Each point lowers the target's maximum
 * shield by 1; points accumulate up to 20 and the whole debuff lasts 60 seconds, refreshed on every
 * hit. The reduction never takes the maximum below zero.
 */
public class FractureEnchantment extends Enchantment {

    public FractureEnchantment() {
        super(Rarity.RARE, EnchantmentCategory.BREAKABLE,
                new EquipmentSlot[]{EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND});
    }

    @Override
    public int getMaxLevel() {
        return 5;
    }

    @Override
    public int getMinCost(int level) {
        // Level 1: 8, level 3: 28, level 5: 48 (only the first levels can appear naturally).
        return 8 + (level - 1) * 10;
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
