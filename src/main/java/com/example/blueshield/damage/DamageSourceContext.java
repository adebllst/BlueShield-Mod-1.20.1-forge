package com.example.blueshield.damage;

import net.minecraft.world.damagesource.DamageSource;

/**
 * Thread-local bridge between {@code LivingEntityMixin} (which sees the DamageSource) and
 * {@code CombatRulesMixin} (which only sees damage / armor / toughness).
 *
 * <p><b>Important:</b> this class must live outside the package declared in
 * {@code blueshield.mixins.json}. Mixin treats every class under the configured mixin package
 * (including subpackages) as owned by that config, and refuses direct references from mixin
 * bytecode with
 * {@code IllegalClassLoadError: ... is in a defined mixin package ... and cannot be referenced directly}.
 * That error is thrown the first time a hit is processed, i.e. it crashes the world.</p>
 */
public final class DamageSourceContext {

    private static final ThreadLocal<DamageSource> CURRENT = new ThreadLocal<>();

    private DamageSourceContext() {
    }

    public static void set(DamageSource source) {
        CURRENT.set(source);
    }

    public static DamageSource get() {
        return CURRENT.get();
    }

    public static void clear() {
        CURRENT.remove();
    }
}
