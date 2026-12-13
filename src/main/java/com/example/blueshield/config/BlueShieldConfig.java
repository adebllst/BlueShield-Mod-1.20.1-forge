package com.example.blueshield.config;

import net.minecraftforge.common.ForgeConfigSpec;

/**
 * Common config for the independent armor / toughness damage formula.
 *
 * <p>Armor and toughness are two separate multiplicative zones:</p>
 *
 * <pre>
 *   finalDamage = damage * (K / (K + armor)) * (T / (T + toughness))
 *   multiplier  = max(armorMultiplier * toughnessMultiplier, minDamageMultiplier)
 * </pre>
 *
 * <p>They are deliberately not added into a single denominator.</p>
 */
public final class BlueShieldConfig {

    public static final ForgeConfigSpec SPEC;

    public static final ForgeConfigSpec.BooleanValue ENABLED;
    public static final ForgeConfigSpec.DoubleValue ARMOR_CONSTANT;
    public static final ForgeConfigSpec.DoubleValue TOUGHNESS_CONSTANT;
    public static final ForgeConfigSpec.DoubleValue MIN_DAMAGE_MULTIPLIER;
    public static final ForgeConfigSpec.BooleanValue APPLY_TO_ALL_DAMAGE_SOURCES;
    public static final ForgeConfigSpec.BooleanValue ENABLE_MOB_SHIELDS;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();

        builder.comment(
                "Blue Shield armor/toughness damage formula.",
                "Armor and toughness are two independent multiplicative zones, not one shared denominator."
        ).push("damage_reduction");

        ENABLED = builder
                .comment("Master switch for the custom armor/toughness formula.",
                        "When false, vanilla CombatRules.getDamageAfterAbsorb is left untouched.")
                .define("enabled", true);

        ARMOR_CONSTANT = builder
                .comment("K in K / (K + armor). Higher K means armor matters less.",
                        "Default 40.0; allowed range 1.0 - 200.0.")
                .defineInRange("armorConstant", 40.0D, 1.0D, 200.0D);

        TOUGHNESS_CONSTANT = builder
                .comment("T in T / (T + toughness). This is a separate multiplier from armor,",
                        "not added to armor in the same denominator.",
                        "Default 20.0; allowed range 1.0 - 200.0.")
                .defineInRange("toughnessConstant", 20.0D, 1.0D, 200.0D);

        MIN_DAMAGE_MULTIPLIER = builder
                .comment("Lower bound applied after multiplying the armor and toughness zones.",
                        "0.0 means no artificial immunity floor; 1.0 effectively disables reduction.",
                        "Default 0.0; allowed range 0.0 - 1.0.")
                .defineInRange("minDamageMultiplier", 0.0D, 0.0D, 1.0D);

        APPLY_TO_ALL_DAMAGE_SOURCES = builder
                .comment("true  = apply to every hit that reaches CombatRules.getDamageAfterAbsorb.",
                        "false = only apply when a direct LivingEntity attacker is known;",
                        "        environmental / unknown sources keep vanilla armor reduction.")
                .define("applyToAllDamageSources", true);

        builder.pop();

        builder.comment(
                "Shield access for non-player entities.",
                "Players always have a shield; this section controls mobs."
        ).push("mobs");

        ENABLE_MOB_SHIELDS = builder
                .comment("true  = a mob whose own armor gives it capacity above 0 acquires a shield",
                        "        the first time it takes damage, using the same formula as players.",
                        "false = only players get shields automatically.",
                        "Mobs can still be given a maximum explicitly with /blueshield max set,",
                        "which works even when this is false.")
                .define("enableMobShields", true);

        builder.pop();

        SPEC = builder.build();
    }

    private BlueShieldConfig() {
    }
}
