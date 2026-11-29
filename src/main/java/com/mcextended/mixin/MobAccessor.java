package com.mcextended.mixin;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Accès à quelques champs privés de Mob. */
@Mixin(Mob.class)
public interface MobAccessor {
	/** Permet de rendre un mob à nouveau « normal » (il pourra disparaître) à la fin d'un événement. */
	@Accessor("persistenceRequired")
	void mcextended$setPersistenceRequired(boolean value);

	/** Les comportements du mob (pour retirer ceux qui gênent un boss). */
	@Accessor("goalSelector")
	GoalSelector mcextended$getGoalSelector();
}
