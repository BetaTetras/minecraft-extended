package com.mcextended.mixin;

import net.minecraft.world.level.BaseSpawner;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Accès à la rotation du monstre (cage récupérée presque vide ou éteinte) et au délai (tests). */
@Mixin(BaseSpawner.class)
public interface BaseSpawnerAccessor {
	@Accessor("spin")
	void mcextended$setSpin(double spin);

	@Accessor("oSpin")
	void mcextended$setOSpin(double oSpin);

	@Accessor("spawnDelay")
	void mcextended$setSpawnDelay(int delay);
}
