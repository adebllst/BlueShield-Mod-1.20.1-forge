package com.example.blueshield.item;

import com.example.blueshield.BlueShieldMod;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * Item registration and creative tab entries.
 */
public final class ModItems {

    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, BlueShieldMod.MODID);

    private static final FoodProperties IRON_APPLE_FOOD = new FoodProperties.Builder()
            .nutrition(4)
            .saturationMod(0.3F)
            .alwaysEat()
            .build();

    private static final FoodProperties DIAMOND_APPLE_FOOD = new FoodProperties.Builder()
            .nutrition(4)
            .saturationMod(0.3F)
            .alwaysEat()
            .build();

    private static final FoodProperties NETHERITE_APPLE_FOOD = new FoodProperties.Builder()
            .nutrition(4)
            .saturationMod(1.2F)
            .alwaysEat()
            .build();

    /**
     * 30 s Shield Boost V + 10 s Shield Regeneration I, but every apple also stacks one level of
     * Iron Apple Allergy which lowers the Boost granted by the <i>next</i> apple
     * ({@code max(1, 5 - allergy)}).
     */
    public static final RegistryObject<Item> IRON_APPLE = ITEMS.register("iron_apple",
            () -> new ShieldAppleItem(new Item.Properties().food(IRON_APPLE_FOOD),
                    ShieldAppleItem.IRON_APPLE_BASE_BOOST, 600, 1, 200, true));

    /** 8 min Shield Boost XX + 60 s Shield Regeneration V. Never triggers the allergy. */
    public static final RegistryObject<Item> DIAMOND_APPLE = ITEMS.register("diamond_apple",
            () -> new ShieldAppleItem(new Item.Properties().food(DIAMOND_APPLE_FOOD).rarity(Rarity.RARE),
                    20, 9600, 5, 1200, false));

    /**
     * End-game tier, made in a smithing table from a Diamond Apple.
     * 10 min Resistance II + 10 min Shield Boost XXX + 2 min Shield Regeneration VIII,
     * with a 3.2 s eating time. Never triggers the allergy.
     */
    public static final RegistryObject<Item> NETHERITE_APPLE = ITEMS.register("netherite_apple",
            () -> new NetheriteAppleItem(
                    new Item.Properties().food(NETHERITE_APPLE_FOOD).rarity(Rarity.EPIC)));

    private ModItems() {
    }

    public static void addCreative(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().equals(CreativeModeTabs.FOOD_AND_DRINKS)) {
            event.accept(IRON_APPLE);
            event.accept(DIAMOND_APPLE);
            event.accept(NETHERITE_APPLE);
        }
    }
}
