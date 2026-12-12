package com.example.blueshield.mixin;

import com.example.blueshield.damage.DamageSourceContext;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Captures the DamageSource while {@link LivingEntity#getDamageAfterArmorAbsorb(DamageSource, float)}
 * is executing. The 1.20.1 {@code CombatRules.getDamageAfterAbsorb(FFF)F} method does not receive
 * the source itself, so this thread-local is only used for the optional
 * {@code applyToAllDamageSources=false} filter. The formula still uses the armor/toughness values
 * passed by the caller; it does not re-read the entity attributes.
 *
 * <p>The target returns {@code float}, so every handler injected into it (HEAD included) must take
 * a {@link CallbackInfoReturnable}. Using {@code CallbackInfo} makes Mixin reject the whole class
 * with "CallbackInfoReturnable is required!" and, with {@code defaultRequire: 0}, the injector is
 * silently dropped instead of failing loudly.</p>
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {

    @Inject(
            method = "getDamageAfterArmorAbsorb(Lnet/minecraft/world/damagesource/DamageSource;F)F",
            at = @At("HEAD"),
            require = 0
    )
    private void blueshield$captureSource(DamageSource source, float damage,
                                          CallbackInfoReturnable<Float> cir) {
        DamageSourceContext.set(source);
    }

    @Inject(
            method = "getDamageAfterArmorAbsorb(Lnet/minecraft/world/damagesource/DamageSource;F)F",
            at = @At("RETURN"),
            require = 0
    )
    private void blueshield$clearSource(DamageSource source, float damage,
                                        CallbackInfoReturnable<Float> cir) {
        DamageSourceContext.clear();
    }
}
