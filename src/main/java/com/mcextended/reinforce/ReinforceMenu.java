package com.mcextended.reinforce;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.ItemCombinerMenu;
import net.minecraft.world.inventory.ItemCombinerMenuSlotDefinition;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/**
 * La fenêtre de l'enclume en netherite : l'objet (emplacement 0), 1 unité de matériau (1), le résultat (2).
 *
 * <p>Le résultat affiché est l'objet sans renforcement : le tirage n'est fait qu'au moment où le joueur le prend
 * (il paye alors le matériau et l'XP), et il remplace tout l'ancien renforcement.
 */
public class ReinforceMenu extends ItemCombinerMenu {
	public static final int ITEM_SLOT = 0;
	public static final int MATERIAL_SLOT = 1;
	public static final int RESULT_SLOT = 2;

	private final DataSlot cost = DataSlot.standalone();

	public ReinforceMenu(int id, Inventory inventory) {
		this(id, inventory, ContainerLevelAccess.NULL);
	}

	public ReinforceMenu(int id, Inventory inventory, ContainerLevelAccess access) {
		super(ReinforceContent.MENU, id, inventory, access, ItemCombinerMenuSlotDefinition.create()
				.withSlot(ITEM_SLOT, 62, 20, ReinforceMaterials::canReinforce)
				.withSlot(MATERIAL_SLOT, 62, 42, stack -> !ReinforceMaterials.canReinforce(stack))
				.withResultSlot(RESULT_SLOT, 119, 30)
				.build());
		addDataSlot(this.cost);
	}

	/** Coût en niveaux d'XP du renforcement en cours (0 = rien à renforcer). */
	public int getCost() {
		return this.cost.get();
	}

	@Override
	protected boolean isValidBlock(BlockState state) {
		return state.is(ReinforceContent.NETHERITE_ANVIL);
	}

	@Override
	public void createResult() {
		ItemStack item = this.inputSlots.getItem(ITEM_SLOT);
		ItemStack material = this.inputSlots.getItem(MATERIAL_SLOT);
		if (ReinforceMaterials.isMaterialFor(item, material)) {
			ItemStack result = item.copyWithCount(1);
			result.remove(ReinforceContent.REINFORCEMENT);
			this.resultSlots.setItem(0, result);
			this.cost.set(ReinforceMaterials.xpCost(material));
		} else {
			this.resultSlots.setItem(0, ItemStack.EMPTY);
			this.cost.set(0);
		}
		broadcastChanges();
	}

	@Override
	protected boolean mayPickup(Player player, boolean hasStack) {
		int cost = this.cost.get();
		return hasStack && cost > 0 && (player.hasInfiniteMaterials() || player.experienceLevel >= cost);
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		// Maj + clic sur le résultat : le tirage doit être fait avant que l'objet soit copié dans l'inventaire.
		if (index == getResultSlot()) {
			Slot slot = this.slots.get(index);
			if (slot.hasItem() && slot.mayPickup(player)) {
				reinforce(player, slot.getItem());
			}
		}
		return super.quickMoveStack(player, index);
	}

	@Override
	protected void onTake(Player player, ItemStack stack) {
		reinforce(player, stack);
		if (!player.hasInfiniteMaterials()) {
			player.giveExperienceLevels(-this.cost.get());
		}
		this.inputSlots.setItem(ITEM_SLOT, ItemStack.EMPTY);
		ItemStack material = this.inputSlots.getItem(MATERIAL_SLOT);
		material.shrink(1);
		this.inputSlots.setItem(MATERIAL_SLOT, material.isEmpty() ? ItemStack.EMPTY : material);
		this.cost.set(0);
	}

	/** Le tirage, côté serveur, une seule fois par objet pris. */
	private void reinforce(Player player, ItemStack stack) {
		if (stack.isEmpty() || stack.has(ReinforceContent.REINFORCEMENT) || !(player.level() instanceof ServerLevel)) {
			return;
		}
		ServerLevel serverLevel = (ServerLevel) player.level();
		Reinforcement rolled = ReinforceRoll.roll(player.getRandom(), stack);
		Reinforcement reinforcement = ReinforceSecrets.rollSecret(serverLevel.getServer(), player.getRandom(), stack, rolled);
		ReinforceContent.apply(stack, reinforcement);
		boolean secret = reinforcement.secret().isPresent();
		this.access.execute((level, pos) -> ReinforceFeedback.start((ServerLevel) level, pos, reinforcement.grade(), secret));
	}
}
