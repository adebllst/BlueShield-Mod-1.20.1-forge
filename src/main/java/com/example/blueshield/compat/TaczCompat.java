package com.example.blueshield.compat;

import com.example.blueshield.enchantment.WeaponEnchantHandler;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.lang.reflect.Method;

/**
 * Soft TACZ compatibility, loaded only when TACZ is present.
 *
 * <p>The class deliberately has no compile-time TACZ imports: it listens for the generic event and
 * recognizes {@code com.tacz.guns.api.event.common.EntityHurtByGunEvent$Pre} by name. The event
 * exposes {@code getAttacker()}, {@code getHurtEntity()} and {@code getLogicalSide()}, which are
 * read reflectively. The gun itself is the attacker's main-hand stack at the moment of the hit.</p>
 */
public final class TaczCompat {

    private static final String GUN_HURT_EVENT =
            "com.tacz.guns.api.event.common.EntityHurtByGunEvent";

    private TaczCompat() {
    }

    @SubscribeEvent
    public static void onGunHurt(Event event) {
        String eventName = event.getClass().getName();
        if (!eventName.startsWith(GUN_HURT_EVENT) || !eventName.endsWith("$Pre")) {
            return;
        }

        try {
            Object side = invoke(event, "getLogicalSide");
            if (side != null && !"SERVER".equals(side.toString())) {
                return;
            }

            Object target = invoke(event, "getHurtEntity");
            Object attacker = invoke(event, "getAttacker");
            if (!(target instanceof LivingEntity hurt) || !(attacker instanceof ServerPlayer shooter)) {
                return;
            }

            WeaponEnchantHandler.apply(shooter, hurt, shooter.getMainHandItem());
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // A different TACZ version may expose slightly different getters; never break the hit.
        }
    }

    private static Object invoke(Object target, String name) throws ReflectiveOperationException {
        Method method = target.getClass().getMethod(name);
        return method.invoke(target);
    }
}
