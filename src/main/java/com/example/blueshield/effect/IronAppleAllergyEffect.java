package com.example.blueshield.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

/**
 * Iron Apple Allergy — the debuff that makes repeated Iron Apples weaker.
 *
 * <p>Each Iron Apple stacks one level and refreshes the 60 second duration. The level is read by
 * {@link com.example.blueshield.item.ShieldAppleItem#allergyLevel} and subtracted from the Boost
 * level the apple would otherwise grant; the Shield Regeneration part is never affected.</p>
 *
 * <p>The effect has no tick behaviour of its own: it is a pure bookkeeping marker, so
 * {@code isDurationEffectTick} is left at the vanilla default.</p>
 */
public class IronAppleAllergyEffect extends MobEffect {

    /** Silver grey, matching the cracked iron-apple icon. */
    public IronAppleAllergyEffect() {
        super(MobEffectCategory.HARMFUL, 0xB8BEC7);
    }
}
