package com.rakku.zombieapocalypseutilities.mixin;

import com.rakku.zombieapocalypseutilities.sun.SunImmunity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The only Mixin of the mod. NeoForge has no event for "does this mob burn in the sun", and vanilla decides it in one
 * place, {@code Mob#isSunBurnTick}, called by zombies, skeletons and phantoms. Answering "no" there stops the burning and
 * the helmet wear without touching fire from other sources. A Mixin cannot be switched off at runtime, so the module
 * switch is checked inside {@link SunImmunity#isProtected}.
 */
@Mixin(Mob.class)
public abstract class MobMixin {
    @Inject(method = "isSunBurnTick", at = @At("HEAD"), cancellable = true)
    private void zau$noSunBurn(CallbackInfoReturnable<Boolean> cir) {
        if (SunImmunity.isProtected((Mob) (Object) this)) {
            cir.setReturnValue(false);
        }
    }
}
