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
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * La petite séquence jouée sur l'enclume quand on renforce un objet (seulement visuelle et sonore, le tirage est
 * déjà fait) : deux coups d'enclume avec des étincelles, puis un troisième coup qui annonce le grade obtenu.
 */
public final class ReinforceFeedback {
	/** Moment de chaque coup, en ticks après la prise de l'objet (20 ticks = 1 s). */
	static final int SECOND_HIT = 8;
	static final int FINAL_HIT = 18;

	private static final List<Sequence> RUNNING = new ArrayList<>();

	private ReinforceFeedback() {
	}

	static void register() {
		ServerTickEvents.END_SERVER_TICK.register(server -> tick());
	}

	/** Lance la séquence sur l'enclume (le premier coup tout de suite). */
	public static void start(ServerLevel level, BlockPos pos, ReinforceGrade grade) {
		Sequence sequence = new Sequence(level, pos.immutable(), grade);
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
		int age;

		Sequence(ServerLevel level, BlockPos pos, ReinforceGrade grade) {
			this.level = level;
			this.pos = pos;
			this.grade = grade;
		}
	}
}
