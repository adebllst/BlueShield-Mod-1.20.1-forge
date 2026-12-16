package com.example.blueshield.shield;

import com.example.blueshield.config.BlueShieldConfig;
import com.example.blueshield.effect.ModEffects;
import com.example.blueshield.network.ModNetwork;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Server-side owner of all live shield values, for <b>any</b> {@link LivingEntity}.
 *
 * <p>A {@link HashMap} keyed by entity UUID is used instead of a capability because the value is
 * session state. It is mirrored into the entity's Forge persistent data (which Forge serialises
 * into the entity NBT for every entity, players included) and read back on the first touch after
 * a relog or chunk reload. Shield Boost sources are session-only; their visual effect carries the
 * remaining timer through a relog.</p>
 *
 * <p><b>Which entities get a shield.</b> Not every mob is tracked — that would be wasted work and
 * would silently change every mob's effective health. An entity is tracked when</p>
 * <ul>
 *   <li>it is a player (always), or</li>
 *   <li>it already has shield data (for example from a command), or</li>
 *   <li>it is a mob, {@code mobs.enableMobShields} is on, and its own armor gives it a capacity
 *       above zero (i.e. it is actually wearing armor).</li>
 * </ul>
 *
 * <p>Player clients still receive the dedicated {@code ShieldSyncPacket} for the HUD. Mobs are not
 * synced over that channel; Jade pulls their values through its own server-data mechanism.</p>
 */
public final class ShieldManager {

    /**
     * Soft cap on tracked entities. Mobs are tracked by UUID, and a mob that is hit once and then
     * unloaded from memory stays in the map (its UUID still matches when the chunk reloads, which
     * is what keeps its shield alive). Without a cap a long-running server would accumulate one
     * entry per distinct armored mob forever, so when the map grows past this the oldest non-player
     * entries are dropped; their NBT copy restores them on the next hit.
     */
    private static final int MAX_TRACKED_ENTITIES = 8192;

    private static final Map<UUID, ShieldData> SHIELDS = new HashMap<>();

    /** UUIDs of tracked players, so eviction never silently wipes a player's shield. */
    private static final Set<UUID> PLAYER_IDS = new HashSet<>();

    private ShieldManager() {
    }

    public static boolean hasShield(LivingEntity entity) {
        return SHIELDS.containsKey(entity.getUUID());
    }

    /** Read-only lookup used by the capacity formula without creating a new entry. */
    public static ShieldData peek(LivingEntity entity) {
        return SHIELDS.get(entity.getUUID());
    }

    /**
     * Whether the damage handler should give this entity a shield at all. Players always qualify;
     * mobs qualify when they already have data, or when mob shields are enabled and their armor
     * actually provides capacity.
     */
    public static boolean canAcquireShield(LivingEntity entity) {
        if (hasShield(entity)) {
            return true;
        }
        if (entity instanceof Player) {
            return true;
        }
        return BlueShieldConfig.ENABLE_MOB_SHIELDS.get()
                && ShieldData.effectiveMax(entity) > 0.0F;
    }

    /**
     * Returns the shield state for {@code entity}, creating it from persistent data (or at full
     * capacity on first contact) when needed.
     */
    public static ShieldData getOrCreate(LivingEntity entity) {
        ShieldData existing = SHIELDS.get(entity.getUUID());
        if (existing != null) {
            return existing;
        }

        // Restore the override and Fracture first: both take part in the capacity calculation.
        ShieldData created = new ShieldData(0.0F, entity.level().getGameTime());
        CompoundTag persisted = entity.getPersistentData();
        if (persisted.contains(ShieldData.NBT_MAX_OVERRIDE)) {
            created.setMaxOverride(persisted.getFloat(ShieldData.NBT_MAX_OVERRIDE));
        }
        if (persisted.contains(ShieldData.NBT_FRACTURE)) {
            created.setFracturePoints(persisted.getInt(ShieldData.NBT_FRACTURE));
        }
        if (persisted.contains(ShieldData.NBT_LAST_DAMAGE)) {
            created.setLastDamageGameTime(persisted.getLong(ShieldData.NBT_LAST_DAMAGE));
        }
        created.readBoostSources(persisted);

        // Put it in the map first: baseCapacity()/effectiveMax() look the data up by UUID, so the
        // restored override and boost sources would otherwise be invisible during this call.
        track(entity, created);

        float maxShield = ShieldData.effectiveMax(entity);
        float initial = maxShield;
        if (persisted.contains(ShieldData.NBT_SHIELD)) {
            initial = Mth.clamp(persisted.getFloat(ShieldData.NBT_SHIELD), 0.0F, maxShield);
        }
        created.setShield(initial);
        return created;
    }

    private static void track(LivingEntity entity, ShieldData data) {
        if (SHIELDS.size() >= MAX_TRACKED_ENTITIES) {
            evictOneNonPlayer();
        }
        SHIELDS.put(entity.getUUID(), data);
        if (entity instanceof Player) {
            PLAYER_IDS.add(entity.getUUID());
        }
    }

    private static void evictOneNonPlayer() {
        Iterator<Map.Entry<UUID, ShieldData>> iterator = SHIELDS.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<UUID, ShieldData> entry = iterator.next();
            if (!PLAYER_IDS.contains(entry.getKey())) {
                iterator.remove();
                return;
            }
        }
        // Only players left; drop nothing rather than wiping someone's shield.
    }

    /**
     * Runs once per entity tick: syncs the Shield Boost display, clamps to the live maximum,
     * applies the (Fast Regen-adjusted) out-of-combat refill and pushes changes to the client.
     *
     * <p>Entities without shield data are ignored — this must never create an entry, because it
     * runs for every living entity in the world.</p>
     */
    public static void tick(LivingEntity entity) {
        ShieldData data = SHIELDS.get(entity.getUUID());
        if (data == null) {
            return;
        }

        long now = entity.level().getGameTime();

        // Milk / expiry removes the visual debuff; drop the Fracture points with it.
        if (data.getFracturePoints() > 0 && entity.getEffect(ModEffects.FRACTURE.get()) == null) {
            data.clearFracturePoints();
        }

        syncBoostDisplay(entity, data, now);

        float maxShield = ShieldData.effectiveMax(entity);
        if (data.getShield() > maxShield) {
            // Equipment was removed, Fracture worsened, or a boost expired: never exceed the cap.
            data.setShield(maxShield);
        } else if (data.getShield() < maxShield
                && now - data.getLastDamageGameTime() >= data.getRegenDelayTicks(entity)) {
            data.setShield(maxShield);
            playShieldFullSound(entity);
        }

        syncIfChanged(entity, data, maxShield);
    }

    /** Glass shatter: played when a hit breaks the shield. */
    public static void playShieldBreakSound(LivingEntity entity) {
        playSoundAt(entity, SoundEvents.GLASS_BREAK, 1.0F, 1.0F);
    }

    /** Beacon activation: played when the shield refills to its maximum. */
    public static void playShieldFullSound(LivingEntity entity) {
        playSoundAt(entity, SoundEvents.BEACON_ACTIVATE, 0.6F, 1.0F);
    }

    private static void playSoundAt(LivingEntity entity, SoundEvent sound, float volume, float pitch) {
        entity.level().playSound(null, entity.getX(), entity.getY(), entity.getZ(),
                sound, SoundSource.PLAYERS, volume, pitch);
    }

    /** Adds one independently timed Shield Boost source and refreshes the visual effect. */
    public static void addBoostSource(LivingEntity entity, int level, int durationTicks) {
        if (level <= 0 || durationTicks <= 0) {
            return;
        }

        ShieldData data = getOrCreate(entity);
        long now = entity.level().getGameTime();
        data.addBoostSource(now, level, durationTicks);

        // The effect is a visual timer; the source list above is the source of truth for capacity.
        entity.addEffect(new MobEffectInstance(ModEffects.SHIELD_BOOST.get(), durationTicks, level - 1,
                false, true, true));
        syncIfChanged(entity, data);
    }

    /** Clamps the current shield to the live maximum and syncs (used after Fracture hits). */
    public static void clampAndSync(LivingEntity entity) {
        ShieldData data = getOrCreate(entity);
        float maxShield = ShieldData.effectiveMax(entity);
        if (data.getShield() > maxShield) {
            data.setShield(maxShield);
        }
        syncIfChanged(entity, data, maxShield);
    }

    /**
     * Applies a command maximum. The override replaces the armor/boost part of the formula but
     * Fracture is still subtracted, so combat debuffs keep working on admin-configured entities.
     */
    public static void setMaxOverride(LivingEntity entity, float value) {
        ShieldData data = getOrCreate(entity);
        data.setMaxOverride(value);
        reapplyMax(entity, data);
    }

    /** Removes a command maximum and falls back to the armor-based capacity. */
    public static void clearMaxOverride(LivingEntity entity) {
        ShieldData data = getOrCreate(entity);
        data.clearMaxOverride();
        reapplyMax(entity, data);
    }

    private static void reapplyMax(LivingEntity entity, ShieldData data) {
        float maxShield = ShieldData.effectiveMax(entity);
        if (data.getShield() > maxShield) {
            data.setShield(maxShield);
        }
        data.invalidateSync();
        persist(entity, data);
        syncIfChanged(entity, data, maxShield);
    }

    /** Full shield after respawn, also clearing temporary sources and the out-of-combat timer. */
    public static void reset(ServerPlayer player) {
        ShieldData data = getOrCreate(player);
        data.clearBoostSources();
        data.clearFracturePoints();
        player.removeEffect(ModEffects.SHIELD_BOOST.get());
        player.removeEffect(ModEffects.FRACTURE.get());

        float maxShield = ShieldData.effectiveMax(player);
        data.setShield(maxShield);
        data.setLastDamageGameTime(player.level().getGameTime());
        data.invalidateSync();
        persist(player, data);
        syncIfChanged(player, data, maxShield);
    }

    /** Saves the value into the entity's persistent data and drops the live entry. */
    public static void saveAndForget(LivingEntity entity) {
        ShieldData data = SHIELDS.remove(entity.getUUID());
        PLAYER_IDS.remove(entity.getUUID());
        if (data != null) {
            persist(entity, data);
        }
    }

    public static void syncIfChanged(LivingEntity entity, ShieldData data) {
        syncIfChanged(entity, data, ShieldData.effectiveMax(entity));
    }

    public static void syncIfChanged(LivingEntity entity, ShieldData data, float maxShield) {
        if (!data.needsSync(maxShield)) {
            return;
        }
        // Only the owning player has a client-side HUD channel; mobs are read by Jade instead.
        if (entity instanceof ServerPlayer player) {
            ModNetwork.sendShield(player, data.getShield(), maxShield);
        }
        data.markSynced(maxShield);
        // Mirror to NBT whenever the value changes, so a chunk unload or a crash cannot lose it.
        persist(entity, data);
    }

    /** Forces a packet even if the cached values look unchanged (login / respawn). */
    public static void forceSync(ServerPlayer player) {
        ShieldData data = getOrCreate(player);
        data.invalidateSync();
        syncIfChanged(player, data);
    }

    /**
     * Keeps the cosmetic Shield Boost effect showing the highest active source. A lower food source
     * can outlive a higher one, so the effect may need to be re-applied at the lower level.
     */
    private static void syncBoostDisplay(LivingEntity entity, ShieldData data, long now) {
        int highest = data.getHighestBoostLevel(now);
        if (highest <= 0) {
            return;
        }

        MobEffectInstance current = entity.getEffect(ModEffects.SHIELD_BOOST.get());
        if (current != null && current.getAmplifier() + 1 >= highest) {
            return;
        }

        long remaining = data.getHighestBoostRemaining(now);
        if (remaining <= 0L) {
            return;
        }
        entity.addEffect(new MobEffectInstance(ModEffects.SHIELD_BOOST.get(),
                (int) Math.min(Integer.MAX_VALUE, remaining), highest - 1, false, true, true));
    }

    private static void persist(LivingEntity entity, ShieldData data) {
        CompoundTag tag = entity.getPersistentData();
        tag.putFloat(ShieldData.NBT_SHIELD, data.getShield());
        tag.putInt(ShieldData.NBT_FRACTURE, data.getFracturePoints());
        tag.putLong(ShieldData.NBT_LAST_DAMAGE, data.getLastDamageGameTime());
        data.writeBoostSources(tag);
        if (data.hasMaxOverride()) {
            tag.putFloat(ShieldData.NBT_MAX_OVERRIDE, data.getMaxOverride());
        } else {
            tag.remove(ShieldData.NBT_MAX_OVERRIDE);
        }
    }

    /** Writes the live state to the entity's persistent data (used when the damage timer moves). */
    public static void persistState(LivingEntity entity, ShieldData data) {
        persist(entity, data);
    }
}
