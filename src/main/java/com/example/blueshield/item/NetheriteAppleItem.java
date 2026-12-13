package com.example.blueshield.item;

import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Netherite Apple — the end-game tier of the shield apples.
 *
 * <p>Uses the exact same machinery as the other apples (an independently timed Boost source plus a
 * normal Regeneration effect), so the 30 Boost levels stack on their own timer instead of
 * overwriting whatever a Diamond Apple is still running:</p>
 *
 * <table border="1">
 *   <caption>Effects per apple</caption>
 *   <tr><th>Effect</th><th>Level</th><th>Duration</th></tr>
 *   <tr><td>Resistance (vanilla)</td><td>II</td><td>10 min</td></tr>
 *   <tr><td>Shield Boost</td><td>XXX</td><td>10 min</td></tr>
 *   <tr><td>Shield Regeneration</td><td>VIII</td><td>2 min</td></tr>
 * </table>
 *
 * <p>Two deliberate details:</p>
 * <ul>
 *   <li>It never triggers {@code iron_apple_allergy}: only the Iron Apple carries that penalty.</li>
 *   <li>Eating takes 64 ticks (3.2 s) instead of the usual 32, so it cannot be chugged mid-fight
 *       like a normal food. For comparison a vanilla golden apple is 32 ticks.</li>
 * </ul>
 *
 * <p>Note on Shield Regeneration VIII: {@link com.example.blueshield.effect.ShieldRegenerationEffect}
 * follows vanilla Regeneration's cadence {@code 50 >> amplifier}, which becomes "every tick" from
 * amplifier 7 upward. That is intended — it mirrors what vanilla Regeneration does at high levels,
 * and this is the top-tier consumable.</p>
 */
public class NetheriteAppleItem extends ShieldAppleItem {

    /** 10 minutes, in ticks. */
    public static final int TEN_MINUTES = 12000;

    /** 2 minutes, in ticks. */
    public static final int TWO_MINUTES = 2400;

    /** Boost levels granted by one Netherite Apple (+4 shield each). */
    public static final int BOOST_LEVEL = 30;

    /** Shield Regeneration level (MobEffect amplifier is this minus one). */
    public static final int REGEN_LEVEL = 8;

    /** Resistance II is amplifier 1. */
    public static final int RESISTANCE_AMPLIFIER = 1;

    /** 3.2 s instead of the vanilla 1.6 s eating time. */
    public static final int USE_DURATION_TICKS = 64;

    public NetheriteAppleItem(Properties properties) {
        super(properties, BOOST_LEVEL, TEN_MINUTES, REGEN_LEVEL, TWO_MINUTES, false);
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return USE_DURATION_TICKS;
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        ItemStack result = super.finishUsingItem(stack, level, entity);

        if (!level.isClientSide) {
            // Vanilla Resistance, unaffected by the shield allergy mechanic.
            entity.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, TEN_MINUTES,
                    RESISTANCE_AMPLIFIER, false, true, true));
        }
        return result;
    }
}
