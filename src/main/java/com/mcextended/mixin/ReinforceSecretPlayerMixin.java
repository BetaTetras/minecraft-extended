package com.mcextended.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mcextended.reinforce.SecretPowers;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Secret Immortel : les dégâts (après l'armure) sont pris sur l'XP avant la vie. */
@Mixin(Player.class)
public abstract class ReinforceSecretPlayerMixin {
	@ModifyExpressionValue(method = "actuallyHurt", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/entity/player/Player;getDamageAfterMagicAbsorb(Lnet/minecraft/world/damagesource/DamageSource;F)F"))
	private float mcextended$immortal(float amount, ServerLevel level, DamageSource source) {
		return SecretPowers.absorbWithXp((Player) (Object) this, source, amount);
	}
}
