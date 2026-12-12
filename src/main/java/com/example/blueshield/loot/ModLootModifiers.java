package com.example.blueshield.loot;

import com.example.blueshield.BlueShieldMod;
import com.mojang.serialization.Codec;
import net.minecraftforge.common.loot.IGlobalLootModifier;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Global loot modifier serializer registration.
 *
 * <p>1.20.1 uses codecs ({@code forge:global_loot_modifier_serializers}); the actual modifiers are
 * declared in {@code data/blueshield/loot_modifiers/*.json} and enabled from
 * {@code data/forge/loot_modifiers/global_loot_modifiers.json}.</p>
 */
public final class ModLootModifiers {

    public static final DeferredRegister<Codec<? extends IGlobalLootModifier>> SERIALIZERS =
            DeferredRegister.create(ForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, BlueShieldMod.MODID);

    private ModLootModifiers() {
    }

    public static void register(IEventBus modEventBus) {
        SERIALIZERS.register(modEventBus);
        SERIALIZERS.register("replace_item",
                () -> (Codec<? extends IGlobalLootModifier>) ReplaceItemLootModifier.CODEC);
    }
}
