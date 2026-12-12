package com.example.blueshield.shield;

import com.example.blueshield.effect.ModEffects;
import com.example.blueshield.enchantment.ModEnchantments;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Per-player shield state plus the (always live) capacity formula.
 *
 * <p>Capacity is not stored: it is recomputed from the player's current attributes, armor/hand
 * enchantments, active Shield Boost sources and the Fracture debuff.</p>
 *
 * <p>Shield Boost sources are kept separately from the vanilla effect so that several sources can
 * run on independent timers: eating an Iron Apple and a Diamond Apple adds two entries, and when
 * one expires only its own levels are removed.</p>
 *
 * <p>This object is only ever touched from the logical server thread. The client keeps a separate
 * read-only copy in {@link com.example.blueshield.client.ClientShieldData}.</p>
 */
public final class ShieldData {

    /** Ticks without damage before the shield refills completely (10 seconds). */
    public static final int REGEN_DELAY_TICKS = 200;

    /** Fast Regen can never take the delay below this many ticks (3 seconds). */
    public static final int MIN_REGEN_DELAY_TICKS = 60;

    /** Extra shield capacity per level of Shield Boost. */
    public static final float SHIELD_PER_BOOST_LEVEL = 4.0F;

    /** NBT keys used to persist the current shield and Fracture points across logout/login. */
    public static final String NBT_SHIELD = "blueshield:shield";
    public static final String NBT_FRACTURE = "blueshield:fracture";

    private float shield;
    private long lastDamageGameTime;

    // Fracture points are intentionally uncapped; the visual effect amplifier is clamped separately.
    private int fracturePoints;

    // Independent Shield Boost sources; the vanilla effect is only a visual timer.
    private final List<BoostSource> boostSources = new ArrayList<>();

    // Last values sent to the owning client; NaN forces the next sync.
    private float lastSyncedShield = Float.NaN;
    private float lastSyncedMax = Float.NaN;

    public ShieldData(float shield, long lastDamageGameTime) {
        this.shield = Math.max(0.0F, shield);
        this.lastDamageGameTime = lastDamageGameTime;
    }

    /**
     * {@code armor + 2 * toughness + Shield enchantment levels + 4 * active boost levels - fracture}.
     */
    public static float computeMax(Player player) {
        double armor = player.getAttributeValue(Attributes.ARMOR);
        double toughness = player.getAttributeValue(Attributes.ARMOR_TOUGHNESS);
        int shieldEnchant = shieldEnchantLevel(player);

        long now = player.level().getGameTime();
        int boostLevel = activeBoostLevel(player, now);
        int fracture = fracturePoints(player);

        double max = armor + 2.0D * toughness + shieldEnchant
                + boostLevel * SHIELD_PER_BOOST_LEVEL - fracture;
        return (float) Math.max(0.0D, max);
    }

    /** Sum of Shield enchantment levels on all armor slots and both hands. */
    private static int shieldEnchantLevel(Player player) {
        int total = 0;
        for (ItemStack stack : player.getArmorSlots()) {
            total += EnchantmentHelper.getItemEnchantmentLevel(ModEnchantments.SHIELD.get(), stack);
        }
        total += EnchantmentHelper.getItemEnchantmentLevel(ModEnchantments.SHIELD.get(), player.getMainHandItem());
        total += EnchantmentHelper.getItemEnchantmentLevel(ModEnchantments.SHIELD.get(), player.getOffhandItem());
        return total;
    }

    /** Sum of Fast Regen levels on all armor slots and both hands. */
    private static int fastRegenLevel(Player player) {
        int total = 0;
        for (ItemStack stack : player.getArmorSlots()) {
            total += EnchantmentHelper.getItemEnchantmentLevel(ModEnchantments.FAST_REGEN.get(), stack);
        }
        total += EnchantmentHelper.getItemEnchantmentLevel(ModEnchantments.FAST_REGEN.get(), player.getMainHandItem());
        total += EnchantmentHelper.getItemEnchantmentLevel(ModEnchantments.FAST_REGEN.get(), player.getOffhandItem());
        return total;
    }

    /**
     * Current boost levels. Custom food sources are summed; the vanilla effect contributes its own
     * level as well, taking the larger of the two so the effect never double-counts a food source.
     */
    private static int activeBoostLevel(Player player, long now) {
        ShieldData data = ShieldManager.peek(player);
        int sourceLevel = 0;
        if (data != null) {
            data.pruneBoostSources(now);
            for (BoostSource source : data.boostSources) {
                sourceLevel += source.level;
            }
        }

        MobEffectInstance effect = player.getEffect(ModEffects.SHIELD_BOOST.get());
        int effectLevel = effect == null ? 0 : effect.getAmplifier() + 1;
        return Math.max(sourceLevel, effectLevel);
    }

    /** Active Fracture points; each point removes 1 maximum shield. No upper cap. */
    private static int fracturePoints(Player player) {
        ShieldData data = ShieldManager.peek(player);
        if (data != null && data.fracturePoints > 0) {
            return data.fracturePoints;
        }

        MobEffectInstance fracture = player.getEffect(ModEffects.FRACTURE.get());
        return fracture == null ? 0 : fracture.getAmplifier() + 1;
    }

    public int getFracturePoints() {
        return fracturePoints;
    }

    public void addFracturePoints(int points) {
        if (points <= 0) {
            return;
        }
        this.fracturePoints = (int) Math.min(Integer.MAX_VALUE, (long) this.fracturePoints + points);
    }

    public void setFracturePoints(int points) {
        this.fracturePoints = Math.max(0, points);
    }

    public void clearFracturePoints() {
        this.fracturePoints = 0;
    }

    /** Out-of-combat delay after Fast Regen, floored at {@link #MIN_REGEN_DELAY_TICKS}. */
    public int getRegenDelayTicks(Player player) {
        int levels = fastRegenLevel(player);
        return Math.max(MIN_REGEN_DELAY_TICKS, REGEN_DELAY_TICKS - levels * 20);
    }

    public void addBoostSource(long now, int level, int durationTicks) {
        if (level <= 0 || durationTicks <= 0) {
            return;
        }
        pruneBoostSources(now);
        boostSources.add(new BoostSource(level, now + durationTicks));
    }

    public void pruneBoostSources(long now) {
        Iterator<BoostSource> iterator = boostSources.iterator();
        while (iterator.hasNext()) {
            if (iterator.next().expiresAt <= now) {
                iterator.remove();
            }
        }
    }

    public int getHighestBoostLevel(long now) {
        pruneBoostSources(now);
        int highest = 0;
        for (BoostSource source : boostSources) {
            highest = Math.max(highest, source.level);
        }
        return highest;
    }

    public long getMaxBoostRemaining(long now) {
        pruneBoostSources(now);
        long remaining = 0L;
        for (BoostSource source : boostSources) {
            remaining = Math.max(remaining, source.expiresAt - now);
        }
        return remaining;
    }

    /** Remaining time of the highest-level source (ties use the longest remaining). */
    public long getHighestBoostRemaining(long now) {
        pruneBoostSources(now);
        int highest = 0;
        long remaining = 0L;
        for (BoostSource source : boostSources) {
            long left = source.expiresAt - now;
            if (source.level > highest) {
                highest = source.level;
                remaining = left;
            } else if (source.level == highest) {
                remaining = Math.max(remaining, left);
            }
        }
        return remaining;
    }

    public void clearBoostSources() {
        boostSources.clear();
    }

    public float getShield() {
        return shield;
    }

    public void setShield(float value) {
        this.shield = Math.max(0.0F, value);
    }

    public long getLastDamageGameTime() {
        return lastDamageGameTime;
    }

    public void setLastDamageGameTime(long gameTime) {
        this.lastDamageGameTime = gameTime;
    }

    public boolean needsSync(float maxShield) {
        return Float.isNaN(lastSyncedShield)
                || Float.isNaN(lastSyncedMax)
                || Math.abs(lastSyncedShield - shield) > 1.0E-4F
                || Math.abs(lastSyncedMax - maxShield) > 1.0E-4F;
    }

    public void markSynced(float maxShield) {
        this.lastSyncedShield = shield;
        this.lastSyncedMax = maxShield;
    }

    public void invalidateSync() {
        this.lastSyncedShield = Float.NaN;
        this.lastSyncedMax = Float.NaN;
    }

    private record BoostSource(int level, long expiresAt) {
    }
}
