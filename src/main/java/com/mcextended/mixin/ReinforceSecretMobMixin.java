package com.mcextended.mixin;

import com.mcextended.reinforce.SecretPowers;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Secret Couronne des ténèbres : un monstre ne peut pas viser le porteur tant qu'il n'a pas été frappé par lui. */
@Mixin(Mob.class)
public abstract class ReinforceSecretMobMixin {
	@ModifyVariable(method = "setTarget", at = @At("HEAD"), argsOnly = true)
	private LivingEntity mcextended$crown(LivingEntity target) {
		return SecretPowers.filterTarget((Mob) (Object) this, target);
	}
}
