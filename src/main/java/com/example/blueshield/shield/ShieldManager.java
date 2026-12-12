package com.example.blueshield.shield;

import com.example.blueshield.effect.ModEffects;
import com.example.blueshield.network.ModNetwork;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Server-side owner of all live shield values.
 *
 * <p>A {@link HashMap} keyed by player UUID is used instead of a capability because the value is
 * session state: it is written to the player's Forge persistent data on logout and read back on
 * login, and reset on respawn. Shield Boost sources are session-only; their visual effect carries
 * the remaining timer through a relog.</p>
 */
public final class ShieldManager {

    private static final Map<UUID, ShieldData> SHIELDS = new HashMap<>();

    private ShieldManager() {
    }

    /**
     * Returns the shield state for {@code player}, creating it from persistent data (or at full
     * capacity on a first join) when needed.
     */
    public static ShieldData getOrCreate(ServerPlayer player) {
        ShieldData existing = SHIELDS.get(player.getUUID());
        if (existing != null) {
            return existing;
        }

        float maxShield = ShieldData.computeMax(player);
        CompoundTag persisted = player.getPersistentData();
        float initial = maxShield;
        if (persisted.contains(ShieldData.NBT_SHIELD)) {
            initial = Mth.clamp(persisted.getFloat(ShieldData.NBT_SHIELD), 0.0F, maxShield);
        }

        ShieldData created = new ShieldData(initial, player.serverLevel().getGameTime());
        if (persisted.contains(ShieldData.NBT_FRACTURE)) {
            created.setFracturePoints(persisted.getInt(ShieldData.NBT_FRACTURE));
        }
        SHIELDS.put(player.getUUID(), created);
        return created;
    }

    /** Read-only lookup used by the capacity formula without creating a new entry. */
    public static ShieldData peek(Player player) {
        return SHIELDS.get(player.getUUID());
    }

    /**
     * Runs once per player tick: syncs the Shield Boost display, clamps to the live maximum,
     * applies the (Fast Regen-adjusted) out-of-combat refill and pushes changes to the client.
     */
    public static void tick(ServerPlayer player) {
        ShieldData data = getOrCreate(player);
        long now = player.serverLevel().getGameTime();

        // Milk / expiry removes the visual debuff; drop the uncapped points with it.
        if (data.getFracturePoints() > 0 && player.getEffect(ModEffects.FRACTURE.get()) == null) {
            data.clearFracturePoints();
        }

        syncBoostDisplay(player, data, now);

        float maxShield = ShieldData.computeMax(player);
        if (data.getShield() > maxShield) {
            // Equipment was removed, Fracture worsened, or a boost expired: never exceed the cap.
            data.setShield(maxShield);
        } else if (data.getShield() < maxShield
                && now - data.getLastDamageGameTime() >= data.getRegenDelayTicks(player)) {
            data.setShield(maxShield);
        }

        syncIfChanged(player, data, maxShield);
    }

    /** Adds one independently timed Shield Boost source and refreshes the visual effect. */
    public static void addBoostSource(ServerPlayer player, int level, int durationTicks) {
        if (level <= 0 || durationTicks <= 0) {
            return;
        }

        ShieldData data = getOrCreate(player);
        long now = player.serverLevel().getGameTime();
        data.addBoostSource(now, level, durationTicks);

        // The effect is a visual timer; the source list above is the source of truth for capacity.
        player.addEffect(new MobEffectInstance(ModEffects.SHIELD_BOOST.get(), durationTicks, level - 1,
                false, true, true));
        syncIfChanged(player, data);
    }

    /** Clamps the current shield to the live maximum and syncs (used after Fracture hits). */
    public static void clampAndSync(ServerPlayer player) {
        ShieldData data = getOrCreate(player);
        float maxShield = ShieldData.computeMax(player);
        if (data.getShield() > maxShield) {
            data.setShield(maxShield);
        }
        syncIfChanged(player, data, maxShield);
    }

    /** Full shield after respawn, also clearing temporary sources and the out-of-combat timer. */
    public static void reset(ServerPlayer player) {
        ShieldData data = getOrCreate(player);
        data.clearBoostSources();
        data.clearFracturePoints();
        player.removeEffect(ModEffects.SHIELD_BOOST.get());
        player.removeEffect(ModEffects.FRACTURE.get());

        float maxShield = ShieldData.computeMax(player);
        data.setShield(maxShield);
        data.setLastDamageGameTime(player.serverLevel().getGameTime());
        data.invalidateSync();
        persist(player, data);
        syncIfChanged(player, data, maxShield);
    }

    /** Saves the value into the player's persistent data and drops the live entry. */
    public static void saveAndForget(ServerPlayer player) {
        ShieldData data = SHIELDS.remove(player.getUUID());
        if (data != null) {
            persist(player, data);
        }
    }

    public static void syncIfChanged(ServerPlayer player, ShieldData data) {
        syncIfChanged(player, data, ShieldData.computeMax(player));
    }

    public static void syncIfChanged(ServerPlayer player, ShieldData data, float maxShield) {
        if (!data.needsSync(maxShield)) {
            return;
        }
        ModNetwork.sendShield(player, data.getShield(), maxShield);
        data.markSynced(maxShield);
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
    private static void syncBoostDisplay(ServerPlayer player, ShieldData data, long now) {
        int highest = data.getHighestBoostLevel(now);
        if (highest <= 0) {
            return;
        }

        MobEffectInstance current = player.getEffect(ModEffects.SHIELD_BOOST.get());
        if (current != null && current.getAmplifier() + 1 >= highest) {
            return;
        }

        long remaining = data.getHighestBoostRemaining(now);
        if (remaining <= 0L) {
            return;
        }
        player.addEffect(new MobEffectInstance(ModEffects.SHIELD_BOOST.get(),
                (int) Math.min(Integer.MAX_VALUE, remaining), highest - 1, false, true, true));
    }

    private static void persist(ServerPlayer player, ShieldData data) {
        player.getPersistentData().putFloat(ShieldData.NBT_SHIELD, data.getShield());
        player.getPersistentData().putInt(ShieldData.NBT_FRACTURE, data.getFracturePoints());
    }
}
