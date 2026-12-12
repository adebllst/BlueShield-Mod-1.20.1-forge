package com.example.blueshield.enchantment;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentCategory;

/**
 * Shield: each level adds 1 point to the wearer's maximum shield. Works on all armor pieces and on
 * shields held in either hand.
 */
public class ShieldCapacityEnchantment extends Enchantment {

    public ShieldCapacityEnchantment() {
        super(Rarity.RARE, EnchantmentCategory.BREAKABLE, allSlots());
    }

    static EquipmentSlot[] allSlots() {
        return new EquipmentSlot[]{
                EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET,
                EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND
        };
    }

    @Override
    public int getMaxLevel() {
        return 20;
    }

    @Override
    public int getMinCost(int level) {
        // Level 1: 1, level 3: 25, level 4: 37 (already out of table range).
        return 1 + (level - 1) * 12;
    }

    @Override
    public int getMaxCost(int level) {
        return getMinCost(level) + 30;
    }

    @Override
    public boolean canEnchant(ItemStack stack) {
        Item item = stack.getItem();
        return item instanceof ArmorItem || stack.is(Items.SHIELD);
    }
}
