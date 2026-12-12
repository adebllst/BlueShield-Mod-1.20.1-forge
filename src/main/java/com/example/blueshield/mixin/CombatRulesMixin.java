package com.example.blueshield.mixin;

import com.example.blueshield.config.BlueShieldConfig;
import com.mojang.logging.LogUtils;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Replaces vanilla's combined armor/toughness formula with two independent multiplicative zones:
 *
 * <pre>
 *   armorMultiplier     = K / (K + armor)
 *   toughnessMultiplier = T / (T + toughness)
 *   multiplier          = max(armorMultiplier * toughnessMultiplier, minDamageMultiplier)
 *   result              = damage * multiplier
 * </pre>
 *
 * <p>1.20.1's real method is {@code getDamageAfterAbsorb(FFF)F}; there is no DamageSource
 * parameter. A {@code require = 0} four-argument injection is also kept for environments where a
 * mod supplies that overload. It is not required for 1.20.1.</p>
 *
 * <p>Protection enchantments are applied later by vanilla, so this class intentionally does not
 * touch them.</p>
 */
@Mixin(CombatRules.class)
public abstract class CombatRulesMixin {

    @Unique
    private static boolean loggedActive;

    @Unique
    private static boolean warnedMissingSource;

    /**
     * Optional four-argument overload, retained for compatibility with environments that provide
     * it. On plain Forge 1.20.1 this target does not exist; {@code require = 0} keeps it optional.
     */
    @Inject(
            method = "getDamageAfterAbsorb(FFFLnet/minecraft/world/damagesource/DamageSource;)F",
            at = @At("HEAD"),
            cancellable = true,
            require = 0
    )
    private static void blueshield$replaceFourArg(float damage, float armor, float toughness,
                                                  DamageSource source,
                                                  CallbackInfoReturnable<Float> cir) {
        blueshield$apply(damage, armor, toughness, source, cir);
    }

    /**
     * The actual 1.20.1 target. Armor and toughness are supplied by the caller, so this method
     * never re-reads the entity attributes.
     */
    @Inject(
            method = "getDamageAfterAbsorb(FFF)F",
            at = @At("HEAD"),
            cancellable = true,
            require = 0
    )
    private static void blueshield$replaceThreeArg(float damage, float armor, float toughness,
                                                   CallbackInfoReturnable<Float> cir) {
        blueshield$apply(damage, armor, toughness, DamageSourceContext.get(), cir);
    }

    private static void blueshield$apply(float damage, float armor, float toughness,
                                         DamageSource source, CallbackInfoReturnable<Float> cir) {
        if (!BlueShieldConfig.ENABLED.get()) {
            return;
        }

        if (!BlueShieldConfig.APPLY_TO_ALL_DAMAGE_SOURCES.get()
                && (source == null || !(source.getEntity() instanceof LivingEntity))) {
            if (source == null && !warnedMissingSource) {
                warnedMissingSource = true;
                LogUtils.getLogger().warn("Could not determine DamageSource for CombatRules; "
                        + "applyToAllDamageSources=false keeps vanilla reduction for these hits. "
                        + "Another CombatRules/LivingEntity mixin may be present.");
            }
            return;
        }

        float armorConstant = BlueShieldConfig.ARMOR_CONSTANT.get().floatValue();
        float toughnessConstant = BlueShieldConfig.TOUGHNESS_CONSTANT.get().floatValue();
        float minimum = BlueShieldConfig.MIN_DAMAGE_MULTIPLIER.get().floatValue();

        float armorMultiplier = armorConstant / (armorConstant + Math.max(0.0F, armor));
        float toughnessMultiplier = toughnessConstant / (toughnessConstant + Math.max(0.0F, toughness));
        float multiplier = Math.max(armorMultiplier * toughnessMultiplier, minimum);

        if (!loggedActive) {
            loggedActive = true;
            LogUtils.getLogger().info("Blue Shield armor formula active: K={}, T={}, minMultiplier={}",
                    armorConstant, toughnessConstant, minimum);
        }

        cir.setReturnValue(damage * multiplier);
    }
}
