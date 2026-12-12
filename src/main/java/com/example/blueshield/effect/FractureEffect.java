package com.example.blueshield.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

/**
 * Fracture: a harmful debuff whose amplifier encodes the number of active Fracture points.
 * The actual maximum-shield reduction is applied by
 * {@link com.example.blueshield.shield.ShieldData#computeMax(net.minecraft.world.entity.player.Player)}.
 */
public class FractureEffect extends MobEffect {

    public FractureEffect() {
        super(MobEffectCategory.HARMFUL, 0x122E92);
    }
}
