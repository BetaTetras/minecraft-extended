package com.mcextended.mixin;

import com.mcextended.enchant.Collector;
import com.mcextended.event.ChallengeEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Le butin d'un monstre de défi va dans le butin du défi. Collectionneur : le butin qui allait tomber part dans
 * l'inventaire (le reste tombe quand même).
 */
@Mixin(Entity.class)
public abstract class EntityMixin {
	@Inject(method = "spawnAtLocation(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/phys/Vec3;)Lnet/minecraft/world/entity/item/ItemEntity;",
			at = @At("HEAD"), cancellable = true)
	private void mcextended$collector(ServerLevel level, ItemStack stack, Vec3 offset, CallbackInfoReturnable<ItemEntity> info) {
		if (ChallengeEvent.takeDrop((Entity) (Object) this, stack)) {
			info.setReturnValue(null);
			return;
		}
		ServerPlayer player = Collector.collectorOf((Entity) (Object) this);
		if (player != null && !stack.isEmpty() && Collector.collect(player, stack).isEmpty()) {
			info.setReturnValue(null);
		}
	}
}
