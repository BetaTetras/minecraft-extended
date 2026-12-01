package com.mcextended.event;

import com.mcextended.MinecraftExtended;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Silverfish;
import net.minecraft.world.level.Level;

/**
 * Le Dévoreur des Profondeurs : un mille-pattes cuirassé géant.
 *
 * <p>Il garde l'IA et le comportement du poisson d'argent (c'est la même famille), mais il a son propre
 * type d'entité pour avoir son propre modèle 3D et sa propre texture. Ses statistiques de combat
 * (600 PV, taille ×5, etc.) sont ses attributs par défaut : un /summon donne le même géant que
 * l'événement {@link DevourerEvent} (sans barre de boss, phases ni récompenses).
 */
public class DevourerEntity extends Silverfish {
	public static final ResourceKey<EntityType<?>> KEY = ResourceKey.create(Registries.ENTITY_TYPE, MinecraftExtended.id("devoreur"));

	/** Même gabarit de base que le poisson d'argent : avec la taille ×5, la boîte de collision reste de 2 × 1,5 blocs. */
	public static final EntityType<DevourerEntity> TYPE = Registry.register(BuiltInRegistries.ENTITY_TYPE, KEY,
			EntityType.Builder.of(DevourerEntity::new, MobCategory.MONSTER)
					.sized(0.4F, 0.3F)
					.eyeHeight(0.13F)
					.clientTrackingRange(10)
					.build(KEY));

	public DevourerEntity(EntityType<? extends Silverfish> type, Level level) {
		super(type, level);
	}

	public static void register() {
		FabricDefaultAttributeRegistry.register(TYPE, createDevourerAttributes());
	}

	/** Les statistiques du boss (la vie de départ est pleine : elle prend la valeur de MAX_HEALTH). */
	public static AttributeSupplier.Builder createDevourerAttributes() {
		return Silverfish.createAttributes()
				.add(Attributes.MAX_HEALTH, 600.0)
				.add(Attributes.ATTACK_DAMAGE, 14.0)
				.add(Attributes.MOVEMENT_SPEED, 0.32)
				.add(Attributes.ARMOR, 12.0)
				.add(Attributes.ARMOR_TOUGHNESS, 6.0)
				.add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
				.add(Attributes.FOLLOW_RANGE, 64.0)
				.add(Attributes.SCALE, 5.0)
				.add(Attributes.STEP_HEIGHT, 1.5);
	}
}
