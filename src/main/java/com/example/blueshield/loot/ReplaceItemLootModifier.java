package com.example.blueshield.loot;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraftforge.common.loot.IGlobalLootModifier;
import net.minecraftforge.common.loot.LootModifier;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Replaces matching item stacks in any loot table with another item at a fixed probability.
 * Used for the 10% iron-ingot -> Iron Apple and diamond -> Diamond Apple substitutions.
 */
public class ReplaceItemLootModifier extends LootModifier {

    public static final Codec<ReplaceItemLootModifier> CODEC = RecordCodecBuilder.create(instance ->
            instance.group(
                    IGlobalLootModifier.LOOT_CONDITIONS_CODEC.fieldOf("conditions")
                            .forGetter(modifier -> modifier.conditions),
                    ForgeRegistries.ITEMS.getCodec().fieldOf("target")
                            .forGetter(modifier -> modifier.target),
                    ForgeRegistries.ITEMS.getCodec().fieldOf("replacement")
                            .forGetter(modifier -> modifier.replacement),
                    Codec.DOUBLE.fieldOf("chance")
                            .forGetter(modifier -> modifier.chance)
            ).apply(instance, ReplaceItemLootModifier::new));

    private final Item target;
    private final Item replacement;
    private final double chance;

    public ReplaceItemLootModifier(LootItemCondition[] conditions, Item target, Item replacement, double chance) {
        super(conditions);
        this.target = target;
        this.replacement = replacement;
        this.chance = chance;
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> generatedLoot, LootContext context) {
        for (int i = 0; i < generatedLoot.size(); i++) {
            ItemStack stack = generatedLoot.get(i);
            if (!stack.isEmpty() && stack.is(target) && context.getRandom().nextDouble() < chance) {
                generatedLoot.set(i, new ItemStack(replacement, stack.getCount()));
            }
        }
        return generatedLoot;
    }

    @Override
    public Codec<? extends IGlobalLootModifier> codec() {
        return CODEC;
    }
}
