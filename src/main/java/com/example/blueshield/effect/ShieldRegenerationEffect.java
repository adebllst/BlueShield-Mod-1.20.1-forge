package com.example.blueshield.effect;

import com.example.blueshield.shield.ShieldData;
import com.example.blueshield.shield.ShieldManager;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;

/**
 * Shield Regeneration.
 *
 * <p>Restores one shield point on the same cadence as vanilla Regeneration:
 * every {@code 50 >> amplifier} ticks (I: every 50 ticks, II: every 25 ticks, ...).
 * It works independently of the out-of-combat rule and never exceeds the current maximum.</p>
 *
 * <p>Works on any {@link LivingEntity}; entities that have no shield yet are ignored rather than
 * being given one, so applying this effect to a random mob via {@code /effect} does nothing.</p>
 */
public class ShieldRegenerationEffect extends MobEffect {

    public ShieldRegenerationEffect() {
        super(MobEffectCategory.BENEFICIAL, 0x2E6BFF);
    }

    @Override
    public void applyEffectTick(LivingEntity entity, int amplifier) {
        // Mob effects tick on both logical sides; the shield only exists on the server.
        if (entity.level().isClientSide()) {
            return;
        }

        ShieldData data = ShieldManager.peek(entity);
        if (data == null) {
            return;
        }

        float maxShield = ShieldData.effectiveMax(entity);
        if (data.getShield() >= maxShield) {
            return;
        }

        float before = data.getShield();
        float after = Math.min(maxShield, before + 1.0F);
        data.setShield(after);
        if (before < maxShield && after >= maxShield) {
            ShieldManager.playShieldFullSound(entity);
        }
        ShieldManager.syncIfChanged(entity, data, maxShield);
    }

    @Override
    public boolean isDurationEffectTick(int duration, int amplifier) {
        int interval = 50 >> amplifier;
        // interval <= 0 means "every tick", mirroring vanilla's regeneration overflow behaviour.
        return interval <= 0 || duration % interval == 0;
    }
}
