package com.example.blueshield.compat.jade;

import com.example.blueshield.BlueShieldMod;
import com.example.blueshield.shield.ShieldData;
import com.example.blueshield.shield.ShieldManager;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.IEntityComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

import java.util.Locale;

/**
 * Jade provider that adds a "Shield: current / max" line to the tooltip.
 *
 * <p><b>How the value reaches the client.</b> Shield values live only on the logical server
 * ({@link ShieldManager}), and {@code ClientShieldData} only mirrors the <i>local player's</i>
 * value, so it cannot describe whatever entity is being looked at. Instead this class implements
 * Jade's own {@link IServerDataProvider}: {@link #appendServerData} runs server side, Jade packs
 * that {@link CompoundTag} and syncs it to the client (about every 250 ms), and
 * {@link #appendTooltip} reads it back from {@link EntityAccessor#getServerData()}. That is the
 * documented Jade mechanism and it needs no extra network channel.</p>
 *
 * <p><b>Which entities show a line.</b> Any {@link LivingEntity} that actually holds shield data:
 * players always, and mobs when they wear armor, were given a maximum with
 * {@code /blueshield max set}, or had Shield Boost applied. Unarmored, unconfigured mobs show no
 * line at all, so the tooltip is not polluted for every cow and zombie in the world.</p>
 */
public enum ShieldEntityProvider implements IEntityComponentProvider, IServerDataProvider<EntityAccessor> {

    INSTANCE;

    /** NBT keys written by the server and read by the client. */
    public static final String NBT_CURRENT = "BlueShieldCurrent";
    public static final String NBT_MAX = "BlueShieldMax";

    /** Bright blue, as requested; {@code TextColor.fromRgb} is the 1.20.1 way to use a raw RGB. */
    public static final int COLOUR = 0x00BFFF;

    /** Must be unique across all Jade plugins and is used for the config toggle key. */
    private static final ResourceLocation UID =
            new ResourceLocation(BlueShieldMod.MODID, "entity_shield");

    @Override
    public void appendServerData(CompoundTag data, EntityAccessor accessor) {
        Entity entity = accessor.getEntity();
        if (!(entity instanceof LivingEntity living)) {
            return;
        }

        ShieldData shield = ShieldManager.peek(living);
        if (shield == null) {
            return;
        }

        float max = ShieldData.effectiveMax(living);
        if (max <= 0.0F) {
            return;
        }

        data.putFloat(NBT_CURRENT, shield.getShield());
        data.putFloat(NBT_MAX, max);
    }

    @Override
    public void appendTooltip(ITooltip tooltip, EntityAccessor accessor, IPluginConfig config) {
        CompoundTag data = accessor.getServerData();
        if (data == null || !data.contains(NBT_CURRENT) || !data.contains(NBT_MAX)) {
            return;
        }

        tooltip.add(Component
                .translatable("jade.blueshield.shield",
                        format(data.getFloat(NBT_CURRENT)), format(data.getFloat(NBT_MAX)))
                .withStyle(style -> style.withColor(TextColor.fromRgb(COLOUR))));
    }

    @Override
    public ResourceLocation getUid() {
        return UID;
    }

    /** Shield values are fractional internally; show "20" rather than "20.0" when whole. */
    private static String format(float value) {
        if (Math.abs(value - Math.round(value)) < 1.0E-4F) {
            return Long.toString(Math.round(value));
        }
        return String.format(Locale.ROOT, "%.1f", value);
    }
}
