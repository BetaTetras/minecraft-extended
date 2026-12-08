package com.mcextended.reinforce;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * La petite séquence jouée sur l'enclume quand on renforce un objet (seulement visuelle et sonore, le tirage est
 * déjà fait) : deux coups d'enclume avec des étincelles, puis un troisième coup qui annonce le grade obtenu.
 *
 * <p>Pour un secret, le troisième coup est remplacé : une demi-seconde de silence, puis un grondement grave (portail
 * de l'End, rugissement lointain, cloche grave) pendant qu'une spirale noire et violette monte autour de
 * l'enclume, et enfin elle éclate, avec le message « Un secret a été forgé… » pour tout le monde.
 */
public final class ReinforceFeedback {
	/** Moment de chaque coup, en ticks après la prise de l'objet (20 ticks = 1 s). */
	static final int SECOND_HIT = 8;
	static final int FINAL_HIT = 18;
	/** Secret : le grondement (après une demi-seconde de silence), puis l'éclat. */
	static final int SECRET_RUMBLE = FINAL_HIT + 10;
	static final int SECRET_BURST = SECRET_RUMBLE + 24;

	private static final List<Sequence> RUNNING = new ArrayList<>();

	private ReinforceFeedback() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(server -> tick());
	}

	/** Lance la séquence sur l'enclume (le premier coup tout de suite). */
	public static void start(ServerLevel level, BlockPos pos, ReinforceGrade grade) {
		start(level, pos, grade, false);
	}

	/** Lance la séquence ; {@code secret} : la séquence spéciale d'un secret à la place du coup final. */
	public static void start(ServerLevel level, BlockPos pos, ReinforceGrade grade, boolean secret) {
		Sequence sequence = new Sequence(level, pos.immutable(), grade, secret);
		hit(sequence, 1.0F);
		RUNNING.add(sequence);
	}

	/** Nombre de séquences en cours (pour les tests). */
	public static int running() {
		return RUNNING.size();
	}

	private static void tick() {
		Iterator<Sequence> iterator = RUNNING.iterator();
		while (iterator.hasNext()) {
			Sequence sequence = iterator.next();
			sequence.age++;
			if (sequence.age == SECOND_HIT) {
				hit(sequence, 1.05F);
			} else if (sequence.secret) {
				if (secretStep(sequence)) {
					iterator.remove();
				}
			} else if (sequence.age >= FINAL_HIT) {
				finale(sequence);
				iterator.remove();
			}
		}
	}

	/** Un coup d'enclume standard et quelques étincelles. */
	private static void hit(Sequence s, float pitch) {
		sound(s, SoundEvents.ANVIL_USE, 0.6F, pitch);
		particles(s, ParticleTypes.ELECTRIC_SPARK, 6, 0.15, 0.05, 0.15, 0.15);
		particles(s, ParticleTypes.CRIT, 4, 0.15, 0.05, 0.15, 0.2);
	}

	private static void finale(Sequence s) {
		switch (s.grade) {
			case RATE -> {
				// Le « pouet » : l'enclume qui craque, l'objet qui se brise, un pschitt et un nuage de fumée.
				sound(s, SoundEvents.ANVIL_DESTROY, 0.5F, 0.6F);
				sound(s, SoundEvents.ITEM_BREAK, 0.8F, 0.5F);
				sound(s, SoundEvents.FIRE_EXTINGUISH, 0.5F, 0.7F);
				particles(s, ParticleTypes.LARGE_SMOKE, 10, 0.2, 0.1, 0.2, 0.01);
				particles(s, ParticleTypes.SMOKE, 15, 0.25, 0.1, 0.25, 0.03);
			}
			case COMMUN -> {
				sound(s, SoundEvents.ANVIL_USE, 0.7F, 1.2F);
				sound(s, SoundEvents.EXPERIENCE_ORB_PICKUP, 0.4F, 1.4F);
				particles(s, new DustParticleOptions(0xDDDDDD, 0.9F), 12, 0.25, 0.15, 0.25, 0.0);
				particles(s, ParticleTypes.CRIT, 8, 0.2, 0.1, 0.2, 0.3);
			}
			case RARE -> {
				sound(s, SoundEvents.ANVIL_USE, 0.7F, 1.2F);
				sound(s, SoundEvents.AMETHYST_BLOCK_CHIME, 1.0F, 1.0F);
				sound(s, SoundEvents.NOTE_BLOCK_CHIME, 0.6F, 1.5F);
				fountain(s, new DustParticleOptions(0x5555FF, 1.0F), 20, 0.6);
				particles(s, ParticleTypes.ENCHANT, 15, 0.3, 0.3, 0.3, 0.5);
			}
			case EPIQUE -> {
				sound(s, SoundEvents.ANVIL_USE, 0.7F, 1.1F);
				sound(s, SoundEvents.ENCHANTMENT_TABLE_USE, 1.0F, 0.9F);
				sound(s, SoundEvents.EVOKER_CAST_SPELL, 0.5F, 1.3F);
				spiral(s, (i, angle) -> new DustParticleOptions(0xAA00AA, 1.1F), 32, 0.8);
				particles(s, ParticleTypes.PORTAL, 40, 0.3, 0.3, 0.3, 0.6);
				particles(s, ParticleTypes.WITCH, 10, 0.3, 0.2, 0.3, 0.05);
			}
			case LEGENDAIRE -> {
				sound(s, SoundEvents.ANVIL_USE, 0.7F, 1.0F);
				sound(s, SoundEvents.PLAYER_LEVELUP, 0.8F, 1.0F);
				sound(s, SoundEvents.NOTE_BLOCK_BELL, 0.7F, 1.2F);
				fountain(s, new DustParticleOptions(0xFFAA00, 1.3F), 30, 1.0);
				fountain(s, ParticleTypes.WAX_OFF, 15, 0.8);
				particles(s, ParticleTypes.ELECTRIC_SPARK, 20, 0.2, 0.6, 0.2, 0.4);
			}
			case ORIGINELLE -> {
				sound(s, SoundEvents.ANVIL_LAND, 0.6F, 0.5F);
				sound(s, SoundEvents.BEACON_ACTIVATE, 1.0F, 0.8F);
				sound(s, SoundEvents.RESPAWN_ANCHOR_CHARGE, 0.7F, 0.9F);
				ring(s, new DustParticleOptions(0xDC1E28, 1.4F), 36, 1.0);
				ring(s, ParticleTypes.FLAME, 16, 0.8);
				particles(s, ParticleTypes.LAVA, 6, 0.2, 0.1, 0.2, 0.0);
			}
			default -> {
				sound(s, SoundEvents.ANVIL_USE, 0.7F, 1.3F);
				sound(s, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 0.8F, 1.0F);
				sound(s, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 0.8F, 1.0F);
				sound(s, SoundEvents.FIREWORK_ROCKET_TWINKLE, 0.8F, 1.0F);
				spiral(s, (i, angle) -> new DustParticleOptions(Mth.hsvToRgb((float) (angle / (Math.PI * 2)) % 1.0F, 0.8F, 1.0F), 1.3F), 64, 1.0);
				particles(s, ParticleTypes.FIREWORK, 60, 0.1, 0.1, 0.1, 0.25);
				particles(s, ParticleTypes.END_ROD, 20, 0.4, 0.5, 0.4, 0.05);
				particles(s, ParticleTypes.TOTEM_OF_UNDYING, 30, 0.3, 0.3, 0.3, 0.5);
			}
		}
	}

	/** Un pas de la séquence d'un secret ; renvoie {@code true} quand elle est finie. */
	private static boolean secretStep(Sequence s) {
		if (s.age < SECRET_RUMBLE) {
			// Le silence : à peine quelques braises qui retombent.
			if (s.age == FINAL_HIT) {
				particles(s, ParticleTypes.SMOKE, 6, 0.2, 0.05, 0.2, 0.0);
			}
			return false;
		}
		if (s.age == SECRET_RUMBLE) {
			sound(s, SoundEvents.END_PORTAL_SPAWN, 0.35F, 0.5F);
			sound(s, SoundEvents.WARDEN_ROAR, 0.25F, 0.5F);
			sound(s, SoundEvents.BELL_BLOCK, 1.0F, 0.5F);
			sound(s, SoundEvents.BELL_RESONATE, 0.8F, 0.6F);
			particles(s, ParticleTypes.SQUID_INK, 12, 0.3, 0.05, 0.3, 0.02);
		}
		if (s.age < SECRET_BURST) {
			// La spirale qui monte : deux bras, un noir et un violet, qui tournent en se resserrant.
			int step = s.age - SECRET_RUMBLE;
			Vec3 top = top(s);
			double height = 2.2 * step / (SECRET_BURST - SECRET_RUMBLE);
			double radius = 1.2 - 0.7 * step / (SECRET_BURST - SECRET_RUMBLE);
			for (int arm = 0; arm < 2; arm++) {
				double angle = step * 0.55 + arm * Math.PI;
				double x = top.x + Math.cos(angle) * radius;
				double z = top.z + Math.sin(angle) * radius;
				s.level.sendParticles(arm == 0 ? new DustParticleOptions(0x120018, 1.6F) : new DustParticleOptions(0x7A1FCC, 1.4F),
						x, top.y - 0.4 + height, z, 2, 0.03, 0.03, 0.03, 0);
				s.level.sendParticles(ParticleTypes.REVERSE_PORTAL, x, top.y - 0.4 + height, z, 2, 0.05, 0.05, 0.05, 0.01);
			}
			if (step % 4 == 0) {
				s.level.sendParticles(ParticleTypes.SCULK_SOUL, top.x, top.y + height * 0.5, top.z, 1, 0.3, 0.3, 0.3, 0.02);
			}
			if (step == 12) {
				sound(s, SoundEvents.SCULK_SHRIEKER_SHRIEK, 0.3F, 0.5F);
			}
			return false;
		}
		// L'éclat.
		sound(s, SoundEvents.RESPAWN_ANCHOR_DEPLETE, 1.0F, 0.5F);
		sound(s, SoundEvents.WARDEN_SONIC_BOOM, 0.4F, 0.6F);
		sound(s, SoundEvents.BELL_BLOCK, 1.0F, 0.35F);
		Vec3 top = top(s);
		for (int i = 0; i < 48; i++) {
			double angle = Math.PI * 2 * i / 48;
			double vx = Math.cos(angle) * 0.35;
			double vz = Math.sin(angle) * 0.35;
			s.level.sendParticles(i % 2 == 0 ? ParticleTypes.REVERSE_PORTAL : ParticleTypes.SOUL_FIRE_FLAME,
					top.x, top.y + 1.6, top.z, 0, vx, (s.level.random.nextDouble() - 0.3) * 0.2, vz, 1.0);
		}
		particles(s, ParticleTypes.SCULK_SOUL, 25, 0.5, 0.8, 0.5, 0.08);
		particles(s, ParticleTypes.SQUID_INK, 20, 0.6, 0.6, 0.6, 0.05);
		s.level.getServer().getPlayerList().broadcastSystemMessage(Component.translatable("mcextended.reinforce.secret_forged")
				.withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.ITALIC), false);
		return true;
	}

	// ------------------------------------------------------------------

	private static Vec3 top(Sequence s) {
		return new Vec3(s.pos.getX() + 0.5, s.pos.getY() + 1.05, s.pos.getZ() + 0.5);
	}

	private static void sound(Sequence s, SoundEvent sound, float volume, float pitch) {
		s.level.playSound(null, s.pos, sound, SoundSource.BLOCKS, volume, pitch);
	}

	private static void sound(Sequence s, Holder<SoundEvent> sound, float volume, float pitch) {
		sound(s, sound.value(), volume, pitch);
	}

	private static void particles(Sequence s, ParticleOptions particle, int count, double dx, double dy, double dz, double speed) {
		Vec3 top = top(s);
		s.level.sendParticles(particle, top.x, top.y, top.z, count, dx, dy, dz, speed);
	}

	/** Une gerbe qui jaillit vers le haut. */
	private static void fountain(Sequence s, ParticleOptions particle, int count, double strength) {
		Vec3 top = top(s);
		for (int i = 0; i < count; i++) {
			double vx = (s.level.random.nextDouble() - 0.5) * 0.3;
			double vz = (s.level.random.nextDouble() - 0.5) * 0.3;
			double vy = strength * (0.5 + s.level.random.nextDouble() * 0.5);
			// count = 0 : la vitesse donnée devient le mouvement de la particule.
			s.level.sendParticles(particle, top.x, top.y, top.z, 0, vx, vy, vz, 0.5);
		}
	}

	/** Un anneau autour de l'enclume. */
	private static void ring(Sequence s, ParticleOptions particle, int count, double radius) {
		Vec3 top = top(s);
		for (int i = 0; i < count; i++) {
			double angle = Math.PI * 2 * i / count;
			s.level.sendParticles(particle, top.x + Math.cos(angle) * radius, top.y, top.z + Math.sin(angle) * radius, 1, 0, 0, 0, 0);
		}
	}

	/** Une spirale qui monte autour de l'enclume. */
	private static void spiral(Sequence s, ParticleFactory factory, int count, double radius) {
		Vec3 top = top(s);
		for (int i = 0; i < count; i++) {
			double angle = Math.PI * 4 * i / count;
			double height = 1.2 * i / count;
			s.level.sendParticles(factory.create(i, angle % (Math.PI * 2)), top.x + Math.cos(angle) * radius,
					top.y - 0.4 + height, top.z + Math.sin(angle) * radius, 1, 0, 0, 0, 0);
		}
	}

	private interface ParticleFactory {
		ParticleOptions create(int index, double angle);
	}

	private static final class Sequence {
		final ServerLevel level;
		final BlockPos pos;
		final ReinforceGrade grade;
		final boolean secret;
		int age;

		Sequence(ServerLevel level, BlockPos pos, ReinforceGrade grade, boolean secret) {
			this.level = level;
			this.pos = pos;
			this.grade = grade;
			this.secret = secret;
		}
	}
}
