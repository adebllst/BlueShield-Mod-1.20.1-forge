package com.example.blueshield.enchantment;

import com.example.blueshield.effect.ModEffects;
import com.example.blueshield.shield.ShieldData;
import com.example.blueshield.shield.ShieldManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Applies the on-hit weapon enchantments (Shield Breaker / Fracture).
 *
 * <p>All entry points (melee, vanilla projectiles, TACZ) call {@link #apply}. A same-tick guard per
 * target prevents the same hit being counted twice when TACZ also fires its own gun event.</p>
 */
public final class WeaponEnchantHandler {

    private static final Map<UUID, Long> LAST_APPLIED = new HashMap<>();

    private WeaponEnchantHandler() {
    }

    public static void apply(ServerPlayer attacker, LivingEntity target, ItemStack... weapons) {
        if (attacker == null || target == null || attacker.getUUID().equals(target.getUUID())) {
            return;
        }

        long now = target.level().getGameTime();
        Long last = LAST_APPLIED.get(target.getUUID());
        if (last != null && last == now) {
            return;
        }

        int breaker = 0;
        int fracture = 0;
        for (ItemStack weapon : weapons) {
            if (weapon == null || weapon.isEmpty()) {
                continue;
            }
            breaker += EnchantmentHelper.getItemEnchantmentLevel(ModEnchantments.SHIELD_BREAKER.get(), weapon);
            fracture += EnchantmentHelper.getItemEnchantmentLevel(ModEnchantments.FRACTURE.get(), weapon);
        }

        if (breaker <= 0 && fracture <= 0) {
            return;
        }

        if (LAST_APPLIED.size() > 256) {
            LAST_APPLIED.clear();
        }
        LAST_APPLIED.put(target.getUUID(), now);

        ShieldData data = ShieldManager.getOrCreate(target);
        if (breaker > 0) {
            data.setShield(Math.max(0.0F, data.getShield() - breaker));
        }

        if (fracture > 0) {
            // No cap on the actual points; the effect amplifier is clamped only because the
            // vanilla effect packet serializes it as a signed byte.
            data.addFracturePoints(fracture);
            int displayAmplifier = Math.min(127, data.getFracturePoints() - 1);
            target.addEffect(new MobEffectInstance(ModEffects.FRACTURE.get(), 1200, displayAmplifier,
                    false, true, true));
        }

        // Fracture may have lowered the maximum; Shield Breaker may have lowered the current value.
        ShieldManager.clampAndSync(target);
    }

    /**
     * For vanilla arrows: read the enchantments from the bow/crossbow (or trident) currently held.
     * Both hands are checked because a bow can be fired from either hand.
     */
    public static ItemStack[] projectileWeapons(ServerPlayer player) {
        ItemStack main = player.getMainHandItem();
        ItemStack offhand = player.getOffhandItem();

        boolean mainWeapon = main.getItem() instanceof ProjectileWeaponItem || main.getItem() instanceof TridentItem;
        boolean offWeapon = offhand.getItem() instanceof ProjectileWeaponItem || offhand.getItem() instanceof TridentItem;

        if (mainWeapon && offWeapon) {
            return new ItemStack[]{main, offhand};
        }
        if (mainWeapon) {
            return new ItemStack[]{main};
        }
        if (offWeapon) {
            return new ItemStack[]{offhand};
        }
        return new ItemStack[]{main};
    }
}
