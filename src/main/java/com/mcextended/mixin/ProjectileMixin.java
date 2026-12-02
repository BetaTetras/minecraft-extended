package com.mcextended.mixin;

import com.mcextended.enchant.Parry;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileDeflection;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Enchantement Parade : renvoie le projectile avant qu'il ne touche. */
@Mixin(Projectile.class)
public abstract class ProjectileMixin {
	@Inject(method = "hitTargetOrDeflectSelf", at = @At("HEAD"), cancellable = true)
	private void mcextended$parry(HitResult hit, CallbackInfoReturnable<ProjectileDeflection> info) {
		if (hit instanceof EntityHitResult entityHit && entityHit.getEntity() instanceof ServerPlayer player
				&& Parry.tryReflect(player, (Projectile) (Object) this)) {
			info.setReturnValue(ProjectileDeflection.REVERSE);
		}
	}
}
