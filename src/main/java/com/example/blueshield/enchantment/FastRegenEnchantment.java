package com.example.blueshield.enchantment;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentCategory;

/**
 * Fast Regen: each equipped piece with this enchantment shortens the out-of-combat shield refill
 * delay by 1 second (20 ticks). The delay is floored at 3 seconds so it can never become instant.
 */
public class FastRegenEnchantment extends Enchantment {

    public FastRegenEnchantment() {
        super(Rarity.UNCOMMON, EnchantmentCategory.BREAKABLE, ShieldCapacityEnchantment.allSlots());
    }

    @Override
    public int getMaxLevel() {
        return 1;
    }

    @Override
    public int getMinCost(int level) {
        return 15;
    }

    @Override
    public int getMaxCost(int level) {
        return 45;
    }

    @Override
    public boolean canEnchant(ItemStack stack) {
        Item item = stack.getItem();
        return item instanceof ArmorItem || stack.is(Items.SHIELD);
    }
}
