package com.example.blueshield.enchantment;

import com.example.blueshield.effect.ModEffects;
import com.example.blueshield.shield.ShieldData;
import com.example.blueshield.shield.ShieldManager;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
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
 * <p>All entry points (melee, vanilla projectiles, TACZ) call {@link #apply}. The attacker is a
 * plain {@link LivingEntity}, <b>not</b> a player: a zombie or skeleton swinging an enchanted
 * sword — or a skeleton firing an enchanted bow — is a legitimate source. Restricting this to
 * players made the enchantments purely cosmetic on mob-held gear.</p>
 *
 * <p><b>Same-tick de-duplication.</b> TACZ fires its own gun event in addition to
 * {@code LivingHurtEvent}, so the same physical hit can reach this class twice. The guard is keyed
 * by (attacker, target) rather than by target alone: two different mobs hitting the same player in
 * one tick are two real hits and must both count, while one attacker's duplicated event is not.</p>
 */
public final class WeaponEnchantHandler {

    /** Ticks of game time per (attacker, target) pair, to absorb TACZ's duplicate event. */
    private static final Map<HitKey, Long> LAST_APPLIED = new HashMap<>();

    private static final int MAX_TRACKED_HITS = 256;

    private WeaponEnchantHandler() {
    }

    public static void apply(LivingEntity attacker, LivingEntity target, ItemStack... weapons) {
        if (attacker == null || target == null || attacker.getUUID().equals(target.getUUID())) {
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

        // Cheap exit first: the overwhelming majority of hits carry no shield enchantment at all,
        // and this runs for every melee hit in the world.
        if (breaker <= 0 && fracture <= 0) {
            return;
        }

        // Never manufacture a shield just to break it: entities that cannot hold one (an unarmored
        // cow, or any mob with mobs.enableMobShields off) are skipped entirely.
        if (!ShieldManager.canAcquireShield(target)) {
            return;
        }

        HitKey key = new HitKey(attacker.getUUID(), target.getUUID());
        long now = target.level().getGameTime();
        Long last = LAST_APPLIED.get(key);
        if (last != null && last == now) {
            return;
        }
        if (LAST_APPLIED.size() > MAX_TRACKED_HITS) {
            LAST_APPLIED.clear();
        }
        LAST_APPLIED.put(key, now);

        ShieldData data = ShieldManager.getOrCreate(target);
        if (breaker > 0) {
            data.setShield(Math.max(0.0F, data.getShield() - breaker));
        }

        if (fracture > 0) {
            // No cap on the actual points; the effect amplifier is clamped only because the
            // vanilla effect packet serializes it as a signed byte.
            data.addFracturePoints(fracture);
            // No cap on the actual points; the effect amplifier is clamped only because the
            // vanilla effect packet serializes it as a signed byte.
            int displayAmplifier = Math.min(127, data.getFracturePoints() - 1);
            target.addEffect(new MobEffectInstance(ModEffects.FRACTURE.get(), 1200, displayAmplifier,
                    false, true, true));
        }

        // Fracture may have lowered the maximum; Shield Breaker may have lowered the current value.
        ShieldManager.clampAndSync(target);
    }

    /**
     * For vanilla projectiles: read the enchantments from the bow/crossbow (or trident) currently
     * held. Both hands are checked because a bow can be fired from either hand.
     *
     * <p>Works for any {@link LivingEntity}, which is what lets a skeleton archer carry the
     * enchantments on its bow.</p>
     */
    public static ItemStack[] projectileWeapons(LivingEntity shooter) {
        ItemStack main = shooter.getMainHandItem();
        ItemStack offhand = shooter.getOffhandItem();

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

    private record HitKey(UUID attacker, UUID target) {
    }
}
