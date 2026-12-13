package com.example.blueshield.effect;

import com.example.blueshield.BlueShieldMod;
import net.minecraft.world.effect.MobEffect;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * Mob effect registration.
 *
 * <p>Effects use blue icons stored under
 * {@code assets/blueshield/textures/mob_effect/}. In 1.20.1 effect icons are stitched into the
 * {@code minecraft:mob_effects} texture atlas by directory source, so no atlas json is required
 * from the mod; the file name simply has to match the registry path.</p>
 */
public final class ModEffects {

    public static final DeferredRegister<MobEffect> MOB_EFFECTS =
            DeferredRegister.create(ForgeRegistries.MOB_EFFECTS, BlueShieldMod.MODID);

    /** Restores 1 shield point on the vanilla regeneration cadence (every 50 >> amplifier ticks). */
    public static final RegistryObject<MobEffect> SHIELD_REGENERATION =
            MOB_EFFECTS.register("shield_regeneration", ShieldRegenerationEffect::new);

    /** Adds 4 shield capacity per level, applied by {@link com.example.blueshield.shield.ShieldData#effectiveMax}. */
    public static final RegistryObject<MobEffect> SHIELD_BOOST =
            MOB_EFFECTS.register("shield_boost", ShieldBoostEffect::new);

    /** Harmful debuff applied by the Fracture enchantment; its amplifier is the number of points - 1. */
    public static final RegistryObject<MobEffect> FRACTURE =
            MOB_EFFECTS.register("fracture", FractureEffect::new);

    /**
     * Iron Apple Allergy: each Iron Apple stacks one level and weakens the next apple's Shield
     * Boost. Icon: {@code textures/mob_effect/iron_apple_allergy.png} (cracked silver apple).
     */
    public static final RegistryObject<MobEffect> IRON_APPLE_ALLERGY =
            MOB_EFFECTS.register("iron_apple_allergy", IronAppleAllergyEffect::new);

    private ModEffects() {
    }
}
