package com.example.blueshield.enchantment;

import com.example.blueshield.BlueShieldMod;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * Enchantment registration.
 *
 * <p>All four enchantments keep their full test levels in {@code getMaxLevel()} so they can be
 * applied with {@code /enchant}, while {@code getMinCost}/{@code getMaxCost} make the high levels
 * effectively impossible to roll at an enchanting table.</p>
 */
public final class ModEnchantments {

    public static final DeferredRegister<Enchantment> ENCHANTMENTS =
            DeferredRegister.create(ForgeRegistries.ENCHANTMENTS, BlueShieldMod.MODID);

    public static final RegistryObject<Enchantment> SHIELD_BREAKER =
            ENCHANTMENTS.register("shield_breaker", ShieldBreakerEnchantment::new);

    public static final RegistryObject<Enchantment> FRACTURE =
            ENCHANTMENTS.register("fracture", FractureEnchantment::new);

    public static final RegistryObject<Enchantment> SHIELD =
            ENCHANTMENTS.register("shield", ShieldCapacityEnchantment::new);

    public static final RegistryObject<Enchantment> FAST_REGEN =
            ENCHANTMENTS.register("fast_regen", FastRegenEnchantment::new);

    private ModEnchantments() {
    }
}
