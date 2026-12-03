package com.mcextended.capture;

import com.mcextended.MinecraftExtended;
import com.mcextended.elite.EliteManager;
import com.mcextended.elite.NemesisManager;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.Vec3;

/** Capture et relâche les mobs (voir {@link SoulOrb}). */
public class SoulOrbItem extends Item {
	public SoulOrbItem(Properties properties) {
		super(properties);
	}

	/** Seulement les mobs paisibles ou neutres qui ne sont pas en colère, et pas l'animal d'un autre joueur. */
	public static boolean canCapture(Player player, Mob mob) {
		if (!mob.isAlive() || mob instanceof Enemy || mob.getType().getCategory() == MobCategory.MONSTER
				|| EliteManager.isElite(mob) || NemesisManager.isNemesis(mob)) {
			return false;
		}
		if (mob instanceof NeutralMob neutral && neutral.isAngry() || mob.getTarget() instanceof Player) {
			return false;
		}
		return !(mob instanceof OwnableEntity ownable) || ownable.getOwnerReference() == null || ownable.getOwnerReference().matches(player);
	}

	static InteractionResult capture(ItemStack stack, Player player, Mob mob) {
		if (!canCapture(player, mob)) {
			player.displayClientMessage(Component.translatable("mcextended.soul_orb.refused").withStyle(ChatFormatting.RED), true);
			return InteractionResult.FAIL;
		}
		ServerLevel level = (ServerLevel) mob.level();
		mob.ejectPassengers();
		mob.stopRiding();
		if (mob.isLeashed()) {
			mob.dropLeash();
		}
		if (mob instanceof Villager villager) {
			leaveVillage(villager);
		}

		CompoundTag tag;
		try (ProblemReporter.ScopedCollector problems = new ProblemReporter.ScopedCollector(mob.problemPath(), MinecraftExtended.LOGGER)) {
			TagValueOutput output = TagValueOutput.createWithContext(problems, level.registryAccess());
			if (!mob.save(output)) {
				return InteractionResult.FAIL;
			}
			tag = output.buildResult();
		}
		tag.remove("Motion");
		tag.remove("fall_distance");
		stack.set(SoulOrb.CAPTURED_MOB, CustomData.of(tag));
		// Sans durabilité maximale, une orbe pleine ne peut pas être réparée avec une autre (le mob serait perdu).
		stack.remove(DataComponents.MAX_DAMAGE);

		effects(level, mob);
		mob.discard();
		player.getCooldowns().addCooldown(stack, SoulOrb.COOLDOWN_TICKS);
		return InteractionResult.SUCCESS;
	}

	/** Libère le lit et le poste de travail, et fixe le métier pour que les échanges ne changent pas ailleurs. */
	private static void leaveVillage(Villager villager) {
		for (var memory : java.util.List.of(MemoryModuleType.HOME, MemoryModuleType.JOB_SITE,
				MemoryModuleType.POTENTIAL_JOB_SITE, MemoryModuleType.MEETING_POINT)) {
			villager.releasePoi(memory);
			villager.getBrain().eraseMemory(memory);
		}
		var profession = villager.getVillagerData().profession();
		if (villager.getVillagerXp() == 0 && !profession.is(VillagerProfession.NONE) && !profession.is(VillagerProfession.NITWIT)) {
			villager.setVillagerXp(1);
		}
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		ItemStack stack = context.getItemInHand();
		CustomData data = stack.get(SoulOrb.CAPTURED_MOB);
		if (data == null) {
			return InteractionResult.PASS;
		}
		if (!(context.getLevel() instanceof ServerLevel level)) {
			return InteractionResult.SUCCESS;
		}
		Player player = context.getPlayer();
		BlockPos clicked = context.getClickedPos();
		BlockPos pos = level.getBlockState(clicked).getCollisionShape(level, clicked).isEmpty() ? clicked : clicked.relative(context.getClickedFace());

		Entity mob;
		try (ProblemReporter.ScopedCollector problems = new ProblemReporter.ScopedCollector(MinecraftExtended.LOGGER)) {
			mob = EntityType.create(TagValueInput.create(problems, level.registryAccess(), data.copyTag()), level, EntitySpawnReason.BUCKET).orElse(null);
		}
		if (mob == null) {
			return InteractionResult.FAIL;
		}
		Vec3 spot = Vec3.atBottomCenterOf(pos);
		mob.snapTo(spot.x, spot.y, spot.z, Mth.wrapDegrees(context.getRotation() + 180.0F), 0.0F);
		if (!level.noCollision(mob)) {
			if (player != null) {
				player.displayClientMessage(Component.translatable("mcextended.soul_orb.no_room").withStyle(ChatFormatting.RED), true);
			}
			return InteractionResult.FAIL;
		}
		if (level.getEntity(mob.getUUID()) != null) {
			mob.setUUID(UUID.randomUUID()); // orbe copiée en créatif
		}
		if (!level.addFreshEntity(mob)) {
			return InteractionResult.FAIL;
		}

		effects(level, mob);
		stack.remove(SoulOrb.CAPTURED_MOB);
		stack.set(DataComponents.MAX_DAMAGE, SoulOrb.DURABILITY);
		if (player != null) {
			player.getCooldowns().addCooldown(stack, SoulOrb.COOLDOWN_TICKS);
			stack.hurtAndBreak(1, player, context.getHand());
		}
		return InteractionResult.SUCCESS;
	}

	private static void effects(ServerLevel level, Entity mob) {
		level.sendParticles(ParticleTypes.SOUL, mob.getX(), mob.getY(0.5), mob.getZ(), 15, mob.getBbWidth() / 2, mob.getBbHeight() / 3, mob.getBbWidth() / 2, 0.03);
		level.playSound(null, mob.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0F, 1.0F);
	}

	// Une orbe pleine n'a plus de durabilité maximale : on dessine nous-mêmes sa barre d'usure.

	private static int damage(ItemStack stack) {
		return stack.getOrDefault(DataComponents.DAMAGE, 0);
	}

	@Override
	public boolean isBarVisible(ItemStack stack) {
		return damage(stack) > 0;
	}

	@Override
	public int getBarWidth(ItemStack stack) {
		return Mth.clamp(Math.round(13.0F - damage(stack) * 13.0F / SoulOrb.DURABILITY), 0, 13);
	}

	@Override
	public int getBarColor(ItemStack stack) {
		return Mth.hsvToRgb(Math.max(0.0F, 1.0F - (float) damage(stack) / SoulOrb.DURABILITY) / 3.0F, 1.0F, 1.0F);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
		CustomData data = stack.get(SoulOrb.CAPTURED_MOB);
		if (data == null) {
			lines.accept(Component.translatable("mcextended.soul_orb.empty").withStyle(ChatFormatting.GRAY));
			return;
		}
		CompoundTag tag = data.copyTag();
		EntityType.byString(tag.getStringOr("id", "")).ifPresent(type -> lines.accept(Component.translatable("mcextended.soul_orb.contains",
				type.getDescription(), Math.round(tag.getFloatOr("Health", 0.0F))).withStyle(ChatFormatting.AQUA)));
	}
}
