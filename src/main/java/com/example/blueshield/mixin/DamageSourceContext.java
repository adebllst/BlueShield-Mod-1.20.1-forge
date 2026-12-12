package com.example.blueshield.mixin;

import net.minecraft.world.damagesource.DamageSource;

/**
 * Small normal helper shared by the two mixins. Keeping the ThreadLocal outside the mixin classes
 * avoids referencing a mixin class directly from another mixin.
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
