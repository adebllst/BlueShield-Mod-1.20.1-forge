package com.example.blueshield.compat.jade;

import net.minecraft.world.entity.LivingEntity;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;

/**
 * Jade (玉) integration.
 *
 * <p>Jade discovers plugins by scanning loaded mod jars for classes annotated with
 * {@link WailaPlugin}; no entry is needed in {@code mods.toml} or {@code META-INF/services}.
 * Because Jade only performs that scan when it is itself installed, this class — and every other
 * class in this package — is never loaded on a setup without Jade, which is what keeps the
 * dependency optional.</p>
 *
 * <p>Two registrations are required, on two different sides:</p>
 * <ul>
 *   <li>{@link #register} (common, server included) registers the
 *       {@link snownee.jade.api.IServerDataProvider} that puts the shield numbers into the tooltip
 *       sync tag;</li>
 *   <li>{@link #registerClient} registers the {@link snownee.jade.api.IEntityComponentProvider}
 *       that draws the line. Registering it without the data provider compiles and runs but the
 *       line silently never appears, because the client has no shield value to read.</li>
 * </ul>
 *
 * <p>Registered for {@link LivingEntity} rather than {@code Player} so the integration keeps
 * working if shields are ever extended to mobs; the provider itself filters on what actually has
 * shield data.</p>
 */
@WailaPlugin
public class BlueShieldJadePlugin implements IWailaPlugin {

    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerEntityDataProvider(ShieldEntityProvider.INSTANCE, LivingEntity.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerEntityComponent(ShieldEntityProvider.INSTANCE, LivingEntity.class);
    }
}
