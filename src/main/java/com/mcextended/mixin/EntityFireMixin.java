package com.mcextended.mixin;

import com.mcextended.meteor.MeteorContent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Armure complète en astérite : insensible au feu et à la lave (pas de dégâts, ne prend pas feu). */
@Mixin(Entity.class)
public abstract class EntityFireMixin {
	@Inject(method = "fireImmune", at = @At("RETURN"), cancellable = true)
	private void mcextended$asteriteFireImmune(CallbackInfoReturnable<Boolean> info) {
		if (!info.getReturnValueZ() && (Object) this instanceof LivingEntity living && MeteorContent.hasFullSet(living)) {
			info.setReturnValue(true);
		}
	}
}
