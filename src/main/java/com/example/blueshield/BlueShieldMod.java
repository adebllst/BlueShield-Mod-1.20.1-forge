package com.example.blueshield;

import com.example.blueshield.compat.TaczCompat;
import com.example.blueshield.config.BlueShieldConfig;
import com.example.blueshield.effect.ModEffects;
import com.example.blueshield.enchantment.ModEnchantments;
import com.example.blueshield.item.ModItems;
import com.example.blueshield.loot.ModLootModifiers;
import com.example.blueshield.network.ModNetwork;
import com.mojang.logging.LogUtils;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

/**
 * Blue Shield entry point.
 *
 * <p>The mod keeps one shield value per player on the logical server, lets the shield absorb
 * incoming damage before health, and mirrors the value to the owning client for the HUD.</p>
 */
@Mod(BlueShieldMod.MODID)
public final class BlueShieldMod {

    /** Mod id. Must match {@code modId} in META-INF/mods.toml. */
    public static final String MODID = "blueshield";

    public static final Logger LOGGER = LogUtils.getLogger();

    public BlueShieldMod() {
        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();

        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, BlueShieldConfig.SPEC);

        ModEffects.MOB_EFFECTS.register(modEventBus);
        ModEnchantments.ENCHANTMENTS.register(modEventBus);
        ModItems.ITEMS.register(modEventBus);
        ModLootModifiers.register(modEventBus);

        modEventBus.addListener(ModItems::addCreative);
        modEventBus.addListener(this::onCommonSetup);
    }

    private void onCommonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            // Network channels must be created after registration and before players join.
            ModNetwork.registerPackets();

            // TACZ is optional: the reflective listener is only registered when the mod is present.
            if (ModList.get().isLoaded("tacz")) {
                MinecraftForge.EVENT_BUS.register(TaczCompat.class);
                LOGGER.info("TACZ detected: gun-hit enchantment compatibility enabled");
            }
        });
    }
}
