package com.example.blueshield.item;

import com.example.blueshield.effect.ModEffects;
import com.example.blueshield.shield.ShieldManager;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Iron Apple / Diamond Apple.
 *
 * <p>Shield Boost is added as an independently timed source (so several apples can stack), while
 * Shield Regeneration uses a normal MobEffectInstance and therefore follows vanilla's
 * "highest level wins, refresh duration" rule.</p>
 *
 * <p><b>Iron Apple Allergy.</b> Eating an Iron Apple always stacks one level of
 * {@link ModEffects#IRON_APPLE_ALLERGY} and refreshes it to 60 seconds. The Boost level actually
 * granted is</p>
 *
 * <pre>
 *   effective = max(1, base - allergyLevel)
 * </pre>
 *
 * <p>where {@code allergyLevel} is read <i>before</i> the new stack is applied, so the first apple
 * (no debuff, level 0) still grants the full 5 levels and the fifth one grants 1:</p>
 *
 * <pre>
 *   allergy 0 -> 5    allergy 1 -> 4    allergy 2 -> 3
 *   allergy 3 -> 2    allergy 4 -> 1    allergy 5+ -> 1
 * </pre>
 *
 * <p>{@code allergyLevel} is the <i>displayed</i> level (amplifier + 1) and 0 when the debuff is
 * absent, which is why "0 级" means "no allergy yet". The Diamond Apple passes
 * {@code allergyPenalty = false} and is therefore completely unaffected.</p>
 */
public class ShieldAppleItem extends Item {

    /** Iron Apple's Boost level before the allergy penalty. 5 levels = 20 shield points. */
    public static final int IRON_APPLE_BASE_BOOST = 5;

    /** Iron Apple Allergy duration in ticks (60 seconds), refreshed on every iron apple. */
    public static final int ALLERGY_TICKS = 1200;

    /**
     * The amplifier is written to a byte on the wire, so levels above 127 cannot be displayed.
     * The penalty is already flat at 1 by level 5, so capping here only protects the packet.
     */
    public static final int MAX_ALLERGY_AMPLIFIER = 127;

    private final int boostLevel;
    private final int boostTicks;
    private final int regenLevel;
    private final int regenTicks;
    private final boolean allergyPenalty;

    public ShieldAppleItem(Item.Properties properties, int boostLevel, int boostTicks,
                           int regenLevel, int regenTicks, boolean allergyPenalty) {
        super(properties);
        this.boostLevel = boostLevel;
        this.boostTicks = boostTicks;
        this.regenLevel = regenLevel;
        this.regenTicks = regenTicks;
        this.allergyPenalty = allergyPenalty;
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        ItemStack result = super.finishUsingItem(stack, level, entity);

        if (!level.isClientSide) {
            int grantedBoost = this.boostLevel;

            if (this.allergyPenalty) {
                // Read the current level first: the apple being eaten must not penalise itself.
                int allergyLevel = allergyLevel(entity);
                grantedBoost = Math.max(1, this.boostLevel - allergyLevel);
                stackAllergy(entity);
            }

            ShieldManager.addBoostSource(entity, grantedBoost, this.boostTicks);

            // Shield Regeneration is never weakened by the allergy and keeps its vanilla stacking.
            entity.addEffect(new MobEffectInstance(ModEffects.SHIELD_REGENERATION.get(),
                    this.regenTicks, this.regenLevel - 1, false, true, true));
        }
        return result;
    }

    /**
     * Current allergy level as shown to the player: {@code 0} when the debuff is absent, otherwise
     * {@code amplifier + 1} (so amplifier 0 shows as "I" and counts as level 1).
     */
    public static int allergyLevel(LivingEntity entity) {
        MobEffectInstance instance = entity.getEffect(ModEffects.IRON_APPLE_ALLERGY.get());
        return instance == null ? 0 : instance.getAmplifier() + 1;
    }

    /**
     * Stacks one allergy level and resets the duration to 60 seconds.
     *
     * <p>Vanilla {@code MobEffectInstance#update} lets a higher amplifier win and takes the new
     * duration with it, so re-applying with {@code amplifier + 1} both stacks and refreshes.</p>
     */
    private static void stackAllergy(LivingEntity entity) {
        MobEffectInstance current = entity.getEffect(ModEffects.IRON_APPLE_ALLERGY.get());
        int amplifier = current == null
                ? 0
                : Math.min(current.getAmplifier() + 1, MAX_ALLERGY_AMPLIFIER);
        entity.addEffect(new MobEffectInstance(ModEffects.IRON_APPLE_ALLERGY.get(),
                ALLERGY_TICKS, amplifier, false, true, true));
    }
}
