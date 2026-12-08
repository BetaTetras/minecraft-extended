package com.mcextended.mixin;

import com.mcextended.drink.Drunkenness;
import com.mcextended.enchant.Parry;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileDeflection;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Enchantement Parade : renvoie le projectile avant qu'il ne touche. Ivresse : tirs moins précis. */
@Mixin(Projectile.class)
public abstract class ProjectileMixin {
	/** Ivresse : les tirs partent moins droit. */
	@ModifyVariable(method = "shoot", at = @At("HEAD"), argsOnly = true, ordinal = 1)
	private float mcextended$drunkAim(float inaccuracy) {
		return ((Projectile) (Object) this).getOwner() instanceof Player player ? inaccuracy + Drunkenness.spread(player) : inaccuracy;
	}

	@Inject(method = "hitTargetOrDeflectSelf", at = @At("HEAD"), cancellable = true)
	private void mcextended$parry(HitResult hit, CallbackInfoReturnable<ProjectileDeflection> info) {
		if (hit instanceof EntityHitResult entityHit && entityHit.getEntity() instanceof ServerPlayer player
				&& Parry.tryReflect(player, (Projectile) (Object) this)) {
			info.setReturnValue(ProjectileDeflection.REVERSE);
		}
	}
}
