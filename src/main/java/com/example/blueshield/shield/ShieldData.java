package com.example.blueshield.shield;

import com.example.blueshield.effect.ModEffects;
import com.example.blueshield.enchantment.ModEnchantments;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Per-entity shield state plus the (always live) capacity formula.
 *
 * <p>Works for <b>any</b> {@link LivingEntity}, not just players: the capacity is derived from the
 * entity's own {@code armor} / {@code armor_toughness} attributes, so a mob wearing armor gets a
 * shield from exactly the same formula a player does. The values are still recomputed on demand,
 * never stored.</p>
 *
 * <p><b>Capacity has two layers</b></p>
 * <ol>
 *   <li>{@link #baseCapacity(LivingEntity)} — armor + 2 × toughness + Shield enchantment
 *       + 1 × active Shield Boost levels. This is what "wearing armor" contributes.</li>
 *   <li>a command override ({@code /blueshield max set}) replaces that whole base, and the
 *       Fracture debuff is still subtracted afterwards:</li>
 * </ol>
 *
 * <pre>
 *   effectiveMax = max(0, (override != null ? override : baseCapacity) - fracturePoints)
 * </pre>
 *
 * <p>So an admin-set maximum wins over armor and Shield Boost, but combat-applied Fracture can
 * still eat into it — that keeps the debuff meaningful. Clear the override with
 * {@code /blueshield max clear} to go back to the armor-based value.</p>
 *
 * <p>Shield Boost sources are kept separately from the vanilla effect so that several sources can
 * run on independent timers: eating an Iron Apple and a Diamond Apple adds two entries, and when
 * one expires only its own levels are removed.</p>
 *
 * <p>This object is only ever touched from the logical server thread. The client keeps a separate
 * read-only copy of <i>its own</i> shield in
 * {@link com.example.blueshield.client.ClientShieldData}; other entities are described through
 * Jade's own sync instead.</p>
 */
public final class ShieldData {

    /** Ticks without damage before the shield refills completely (10 seconds). */
    public static final int REGEN_DELAY_TICKS = 200;

    /** Fast Regen can never take the delay below this many ticks (3 seconds). */
    public static final int MIN_REGEN_DELAY_TICKS = 60;

    /** Extra shield capacity per level of Shield Boost. */
    public static final float SHIELD_PER_BOOST_LEVEL = 1.0F;

    /** NBT keys used to persist state across logout/login and chunk unload. */
    public static final String NBT_SHIELD = "blueshield:shield";
    public static final String NBT_FRACTURE = "blueshield:fracture";
    public static final String NBT_MAX_OVERRIDE = "blueshield:max_override";
    public static final String NBT_LAST_DAMAGE = "blueshield:last_damage";
    public static final String NBT_BOOST_SOURCES = "blueshield:boost_sources";

    private float shield;
    private long lastDamageGameTime;

    // Fracture points are uncapped; only the visual amplifier is clamped when it is sent.
    private int fracturePoints;

    // Command / API override of the maximum. null means "no override, use the armor formula".
    private Float maxOverride;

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
     * The armor/boost contribution only: {@code armor + 2 * toughness + Shield enchantment levels
     * + 4 * active boost levels}. Does <b>not</b> include the command override or Fracture.
     */
    public static float baseCapacity(LivingEntity entity) {
        double armor = entity.getAttributeValue(Attributes.ARMOR);
        double toughness = entity.getAttributeValue(Attributes.ARMOR_TOUGHNESS);
        int shieldEnchant = shieldEnchantLevel(entity);

        long now = entity.level().getGameTime();
        int boostLevel = activeBoostLevel(entity, now);

        double base = armor + 2.0D * toughness + shieldEnchant
                + boostLevel * SHIELD_PER_BOOST_LEVEL;
        return (float) Math.max(0.0D, base);
    }

    /**
     * The number the shield is actually capped at:
     * {@code max(0, (override != null ? override : baseCapacity) - fracturePoints)}.
     */
    public static float effectiveMax(LivingEntity entity) {
        return effectiveMax(entity, ShieldManager.peek(entity));
    }

    /**
     * Same as {@link #effectiveMax(LivingEntity)} but against explicit state.
     *
     * <p>Needed while an entry is being created: it is not in {@link ShieldManager}'s map yet, so
     * the map-based lookup would miss a restored command override and compute an armor-only
     * maximum for the initial shield value.</p>
     */
    public static float effectiveMax(LivingEntity entity, ShieldData data) {
        float base = data != null && data.maxOverride != null
                ? data.maxOverride
                : baseCapacity(entity);
        return Math.max(0.0F, base - fracturePoints(entity, data));
    }

    /** Sum of Shield enchantment levels on all armor slots and both hands. */
    private static int shieldEnchantLevel(LivingEntity entity) {
        int total = 0;
        for (ItemStack stack : entity.getArmorSlots()) {
            total += EnchantmentHelper.getItemEnchantmentLevel(ModEnchantments.SHIELD.get(), stack);
        }
        total += EnchantmentHelper.getItemEnchantmentLevel(ModEnchantments.SHIELD.get(), entity.getMainHandItem());
        total += EnchantmentHelper.getItemEnchantmentLevel(ModEnchantments.SHIELD.get(), entity.getOffhandItem());
        return total;
    }

    /** Sum of Fast Regen levels on all armor slots and both hands. */
    private static int fastRegenLevel(LivingEntity entity) {
        int total = 0;
        for (ItemStack stack : entity.getArmorSlots()) {
            total += EnchantmentHelper.getItemEnchantmentLevel(ModEnchantments.FAST_REGEN.get(), stack);
        }
        total += EnchantmentHelper.getItemEnchantmentLevel(ModEnchantments.FAST_REGEN.get(), entity.getMainHandItem());
        total += EnchantmentHelper.getItemEnchantmentLevel(ModEnchantments.FAST_REGEN.get(), entity.getOffhandItem());
        return total;
    }

    /**
     * Current boost levels. Custom food sources are summed; the vanilla effect contributes its own
     * level as well, taking the larger of the two so the effect never double-counts a food source.
     */
    private static int activeBoostLevel(LivingEntity entity, long now) {
        ShieldData data = ShieldManager.peek(entity);
        int sourceLevel = 0;
        if (data != null) {
            data.pruneBoostSources(now);
            for (BoostSource source : data.boostSources) {
                sourceLevel += source.level;
            }
        }

        MobEffectInstance effect = entity.getEffect(ModEffects.SHIELD_BOOST.get());
        int effectLevel = effect == null ? 0 : effect.getAmplifier() + 1;
        return Math.max(sourceLevel, effectLevel);
    }

    /** Active Fracture points; each removes 1 maximum shield. No upper cap. */
    private static int fracturePoints(LivingEntity entity, ShieldData data) {
        if (data != null && data.fracturePoints > 0) {
            return data.fracturePoints;
        }

        MobEffectInstance fracture = entity.getEffect(ModEffects.FRACTURE.get());
        return fracture == null ? 0 : fracture.getAmplifier() + 1;
    }

    public boolean hasMaxOverride() {
        return maxOverride != null;
    }

    /** {@code null} when no override is set. */
    public Float getMaxOverride() {
        return maxOverride;
    }

    public void setMaxOverride(float value) {
        this.maxOverride = Math.max(0.0F, value);
    }

    public void clearMaxOverride() {
        this.maxOverride = null;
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
    public int getRegenDelayTicks(LivingEntity entity) {
        int levels = fastRegenLevel(entity);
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

    /**
     * Writes the independent boost sources into the entity's persistent data, so stacked apples
     * survive a server restart instead of degrading to the visual effect's single level.
     */
    public void writeBoostSources(CompoundTag tag) {
        if (boostSources.isEmpty()) {
            tag.remove(NBT_BOOST_SOURCES);
            return;
        }
        ListTag list = new ListTag();
        for (BoostSource source : boostSources) {
            CompoundTag entry = new CompoundTag();
            entry.putInt("level", source.level);
            entry.putLong("expiresAt", source.expiresAt);
            list.add(entry);
        }
        tag.put(NBT_BOOST_SOURCES, list);
    }

    /** Restores what {@link #writeBoostSources(CompoundTag)} wrote. */
    public void readBoostSources(CompoundTag tag) {
        boostSources.clear();
        if (!tag.contains(NBT_BOOST_SOURCES, 9)) {
            return;
        }
        ListTag list = tag.getList(NBT_BOOST_SOURCES, 10);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            int level = entry.getInt("level");
            long expiresAt = entry.getLong("expiresAt");
            if (level > 0) {
                boostSources.add(new BoostSource(level, expiresAt));
            }
        }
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
