package com.mcextended.capture;

import com.mcextended.MinecraftExtended;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;

/**
 * L'orbe d'âme : clic droit sur un mob paisible pour le garder dedans, clic droit sur un bloc pour le relâcher.
 * Le mob garde toutes ses données (vie, nom, échanges, propriétaire, inventaire…).
 */
public final class SoulOrb {
	/** Nombre de mobs relâchés avant que l'orbe se brise. */
	public static final int DURABILITY = 8;
	/** Pause entre deux utilisations, pour ne pas relâcher le mob en gardant le clic enfoncé. */
	static final int COOLDOWN_TICKS = 20;

	/** Les données du mob gardé dans l'orbe (absent = orbe vide). */
	public static final DataComponentType<CustomData> CAPTURED_MOB = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
			MinecraftExtended.id("captured_mob"),
			DataComponentType.<CustomData>builder().persistent(CustomData.CODEC).networkSynchronized(CustomData.STREAM_CODEC).build());

	private static final ResourceKey<Item> KEY = ResourceKey.create(Registries.ITEM, MinecraftExtended.id("soul_orb"));
	public static final Item ITEM = Registry.register(BuiltInRegistries.ITEM, KEY,
			new SoulOrbItem(new Item.Properties().durability(DURABILITY).setId(KEY)));

	private SoulOrb() {
	}

	public static void register() {
		ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(entries -> entries.addAfter(Items.LEAD, ITEM));
		// Passe avant l'interaction normale du mob : sinon le villageois ouvrirait ses échanges.
		UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			ItemStack stack = player.getItemInHand(hand);
			if (!stack.is(ITEM) || stack.has(CAPTURED_MOB) || player.isSpectator() || !(entity instanceof Mob mob)) {
				return InteractionResult.PASS;
			}
			if (player.getCooldowns().isOnCooldown(stack)) {
				return InteractionResult.FAIL;
			}
			return level.isClientSide() ? InteractionResult.SUCCESS : SoulOrbItem.capture(stack, player, mob);
		});
	}
}
