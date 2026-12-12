package com.example.blueshield.item;

import com.example.blueshield.effect.ModEffects;
import com.example.blueshield.shield.ShieldManager;
import net.minecraft.server.level.ServerPlayer;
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
 */
public class ShieldAppleItem extends Item {

    private final int boostLevel;
    private final int boostTicks;
    private final int regenLevel;
    private final int regenTicks;

    public ShieldAppleItem(Item.Properties properties, int boostLevel, int boostTicks,
                           int regenLevel, int regenTicks) {
        super(properties);
        this.boostLevel = boostLevel;
        this.boostTicks = boostTicks;
        this.regenLevel = regenLevel;
        this.regenTicks = regenTicks;
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        ItemStack result = super.finishUsingItem(stack, level, entity);

        if (!level.isClientSide && entity instanceof ServerPlayer player) {
            ShieldManager.addBoostSource(player, boostLevel, boostTicks);
            player.addEffect(new MobEffectInstance(ModEffects.SHIELD_REGENERATION.get(), regenTicks,
                    regenLevel - 1, false, true, true));
        }
        return result;
    }
}
