package com.example.blueshield.shield;

import com.example.blueshield.BlueShieldMod;
import com.example.blueshield.enchantment.WeaponEnchantHandler;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Server-side gameplay hooks.
 *
 * <p><b>Damage ordering (important for 1.20.1):</b> Forge fires {@link LivingHurtEvent} from
 * {@code LivingEntity#actuallyHurt}, i.e. <i>before</i> armor, enchantment and resistance
 * reduction. {@code event.getAmount()} is therefore raw incoming damage. The shield applies only
 * the Resistance effect itself and then leaves the overflow in the event; vanilla keeps processing
 * it afterwards (armor, enchantments, absorption, then health).</p>
 *
 * <p><b>Shields are no longer player-only.</b> Every handler here works on a plain
 * {@link LivingEntity}; whether a given entity actually gets a shield is decided by
 * {@link ShieldManager#canAcquireShield}. That keeps the shield off ordinary unarmored mobs while
 * letting armored mobs, command-configured mobs and players share one code path.</p>
 */
@Mod.EventBusSubscriber(modid = BlueShieldMod.MODID)
public final class ShieldEventHandler {

    /** Resistance reduces 20% per level, capped at 100%. */
    private static final float RESISTANCE_PER_LEVEL = 0.2F;

    private ShieldEventHandler() {
    }

    @SubscribeEvent
    public static void onLivingHurt(LivingHurtEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide()) {
            return;
        }
        // Mobs only qualify when they wear armor or were configured explicitly; see canAcquireShield.
        if (!ShieldManager.canAcquireShield(entity)) {
            return;
        }

        ShieldData data = ShieldManager.getOrCreate(entity);
        // Any damage attempt resets the out-of-combat timer, even damage the shield can't absorb.
        data.setLastDamageGameTime(entity.level().getGameTime());

        DamageSource source = event.getSource();
        // Void damage and /kill carry bypasses_invulnerability. They must hit health directly.
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return;
        }

        float rawDamage = event.getAmount();
        if (rawDamage <= 0.0F) {
            return;
        }

        // Shield Breaker / Fracture are applied before the shield absorbs the hit, so the extra
        // shield loss counts against this same attack.
        applyWeaponEnchantments(source, entity);

        float resistance = resistanceFactor(entity, source);
        float effectiveDamage = rawDamage * (1.0F - resistance);
        if (effectiveDamage <= 0.0F) {
            // Fully resisted by the Resistance effect: nothing for the shield to do.
            event.setAmount(0.0F);
            return;
        }

        float currentShield = data.getShield();
        if (currentShield <= 0.0F) {
            // No shield left: let vanilla handle the hit untouched.
            ShieldManager.syncIfChanged(entity, data);
            return;
        }

        float absorbed = Math.min(currentShield, effectiveDamage);
        float overflow = effectiveDamage - absorbed;
        data.setShield(currentShield - absorbed);

        if (overflow <= 0.0F) {
            // Fully absorbed. Forge skips the rest of actuallyHurt when the amount is <= 0, which
            // also means no armor durability loss and no hurt animation for a blocked hit.
            event.setAmount(0.0F);
        } else {
            // Vanilla will apply the Resistance effect again after this event. Divide it back out
            // so the health portion is not reduced twice by Resistance. Armor still applies to
            // that portion (armor protects health, not the shield), so the final health loss can
            // be lower than the raw overflow.
            event.setAmount(overflow / (1.0F - resistance));
        }

        ShieldManager.syncIfChanged(entity, data);
    }

    private static void applyWeaponEnchantments(DamageSource source, LivingEntity target) {
        if (source.is(DamageTypeTags.IS_PROJECTILE)) {
            if (source.getDirectEntity() instanceof AbstractArrow arrow
                    && arrow.getOwner() instanceof LivingEntity shooter) {
                WeaponEnchantHandler.apply(shooter, target,
                        WeaponEnchantHandler.projectileWeapons(shooter));
            }
            // TACZ bullets are handled by TaczCompat's gun event.
            return;
        }

        // Any living attacker, not just ServerPlayer: mob-held Shield Breaker / Fracture must work.
        if (source.getEntity() instanceof LivingEntity attacker) {
            WeaponEnchantHandler.apply(attacker, target, attacker.getMainHandItem());
        }
    }

    /**
     * Ticks shields for non-player entities. Players keep using {@link #onPlayerTick} below, which
     * is the long-standing path; {@link LivingEvent.LivingTickEvent} fires for players too, so they
     * are skipped here to avoid ticking a player twice.
     */
    @SubscribeEvent
    public static void onLivingTick(LivingEvent.LivingTickEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity instanceof Player) {
            return;
        }
        if (entity.level().isClientSide()) {
            return;
        }
        ShieldManager.tick(entity);
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        if (event.player instanceof ServerPlayer player) {
            ShieldManager.tick(player);
        }
    }

    /**
     * Persists a mob's shield when it leaves the level (death, despawn, dimension change) and drops
     * the live entry. Players have their own logout hook below.
     */
    @SubscribeEvent
    public static void onEntityLeaveLevel(EntityLeaveLevelEvent event) {
        if (event.getLevel().isClientSide()) {
            return;
        }
        if (event.getEntity() instanceof LivingEntity living && !(living instanceof Player)) {
            ShieldManager.saveAndForget(living);
        }
    }

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ShieldManager.getOrCreate(player);
            ShieldManager.forceSync(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ShieldManager.saveAndForget(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ShieldManager.reset(player);
        }
    }

    private static float resistanceFactor(LivingEntity entity, DamageSource source) {
        // Match vanilla's getDamageAfterMagicAbsorb: these tags skip the Resistance effect.
        if (source.is(DamageTypeTags.BYPASSES_RESISTANCE) || source.is(DamageTypeTags.BYPASSES_EFFECTS)) {
            return 0.0F;
        }

        MobEffectInstance resistance = entity.getEffect(MobEffects.DAMAGE_RESISTANCE);
        if (resistance == null) {
            return 0.0F;
        }

        return Math.min(1.0F, RESISTANCE_PER_LEVEL * (resistance.getAmplifier() + 1));
    }
}
