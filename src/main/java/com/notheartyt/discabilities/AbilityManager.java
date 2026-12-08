package com.notheartyt.discabilities;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.UUID;

/**
 * All ability logic. Runs only on the logical server (called from the ThrownDisc mixin after the
 * original code already checked the side). State is static but fully reset on server stop.
 */
public final class AbilityManager {
	private AbilityManager() {}

	public enum Result { NOT_APPLICABLE, ACTIVATED, ON_COOLDOWN }

	// ---- tiny scheduler (server thread only) -------------------------------------------------
	private record Scheduled(long at, long seq, Runnable task) {}

	private static final PriorityQueue<Scheduled> QUEUE = new PriorityQueue<>(
			(a, b) -> a.at != b.at ? Long.compare(a.at, b.at) : Long.compare(a.seq, b.seq));
	private static long tick = 0;
	private static long seq = 0;
	private static final Map<UUID, long[]> COOLDOWNS = new HashMap<>();

	static long now() {
		return tick;
	}

	static void schedule(long atTick, Runnable task) {
		QUEUE.add(new Scheduled(Math.max(atTick, tick + 1), seq++, task));
	}

	static void tick() {
		tick++;
		Scheduled s;
		while ((s = QUEUE.peek()) != null && s.at <= tick) {
			QUEUE.poll();
			try {
				s.task.run();
			} catch (RuntimeException ex) {
				DiscAbilitiesMod.LOG.error("Scheduled ability task failed", ex);
			}
		}
		if (tick % 1200 == 0) { // purge finished cooldowns so the map cannot grow forever
			COOLDOWNS.values().removeIf(arr -> {
				for (long t : arr) if (t > tick) return false;
				return true;
			});
		}
	}

	static void reset() {
		QUEUE.clear();
		COOLDOWNS.clear();
		tick = 0;
	}

	// ---- entry points called by the mixin ------------------------------------------------------
	public static Result onEntityHit(ServerLevel level, Entity owner, ItemStack disc, Entity target) {
		DiscAbility ability = DiscAbility.fromStack(disc);
		if (ability == null || !(owner instanceof ServerPlayer player) || target == null || target == owner) {
			return Result.NOT_APPLICABLE;
		}
		Vec3 where = target.position().add(0, target.getBbHeight() * 0.5, 0);
		switch (ability) {
			case ULTIMATE_EFFECT:
				if (!(target instanceof ServerPlayer)) return Result.NOT_APPLICABLE; // players only
				break;
			case OBSIDIAN_CAGE:
				if (!(target instanceof LivingEntity le) || !le.isAlive()) return Result.NOT_APPLICABLE;
				break;
			default:
				break;
		}
		return activate(level, player, ability, where, target);
	}

	public static Result onBlockHit(ServerLevel level, Entity owner, ItemStack disc, Vec3 location) {
		DiscAbility ability = DiscAbility.fromStack(disc);
		if (ability == null || !ability.triggersOnBlock || !(owner instanceof ServerPlayer player)) {
			return Result.NOT_APPLICABLE;
		}
		return activate(level, player, ability, location, null);
	}

	// ---- core ------------------------------------------------------------------------------------
	private static Result activate(ServerLevel level, ServerPlayer player, DiscAbility ability, Vec3 where, Entity target) {
		if (AbilityConfig.cooldownsEnabled) { // cooldown master switch (/discabilities cooldown true|false)
			long[] readyAt = COOLDOWNS.computeIfAbsent(player.getUUID(), k -> new long[DiscAbility.values().length]);
			long ready = readyAt[ability.ordinal()];
			if (tick < ready) {
				long secondsLeft = (ready - tick + 19) / 20;
				notifyPlayer(player, ability.displayName + " cooldown: " + secondsLeft + "s");
				return Result.ON_COOLDOWN;
			}
			readyAt[ability.ordinal()] = tick + ability.cooldownTicks();
		}

		switch (ability) {
			case THUNDERSTORM -> thunderstorm(level, player, where);
			case ULTIMATE_EFFECT -> ultimateEffect(level, (ServerPlayer) target);
			case OBSIDIAN_CAGE -> obsidianCage(level, target);
			case DIVINE_HEALING -> divineHealing(level, player);
			case WIND_BLAST -> windBlast(level, player, where);
		}
		return Result.ACTIVATED;
	}

	// ---- action-bar message (looked up by reflection: the method name differs between MC versions) ----
	private static boolean noticeResolved = false;
	private static Method noticeMethod = null;
	private static boolean noticeHasBool = false;

	private static void notifyPlayer(ServerPlayer player, String text) {
		try {
			if (!noticeResolved) {
				noticeResolved = true;
				for (String name : new String[] {"sendOverlayMessage", "displayClientMessage", "sendSystemMessage"}) {
					for (Method m : ServerPlayer.class.getMethods()) {
						if (!m.getName().equals(name)) continue;
						Class<?>[] pt = m.getParameterTypes();
						if (pt.length == 1 && pt[0].isAssignableFrom(Component.class)) {
							noticeMethod = m;
							noticeHasBool = false;
							break;
						}
						if (pt.length == 2 && pt[0].isAssignableFrom(Component.class) && pt[1] == boolean.class) {
							noticeMethod = m;
							noticeHasBool = true;
							break;
						}
					}
					if (noticeMethod != null) break;
				}
			}
			if (noticeMethod == null) return;
			Component c = Component.literal(text);
			if (noticeHasBool) noticeMethod.invoke(player, c, true);
			else noticeMethod.invoke(player, c);
		} catch (ReflectiveOperationException | RuntimeException e) {
			noticeMethod = null; // give up quietly, the message is only a nice-to-have
		}
	}

	// ---- 1. THUNDERSTORM ---------------------------------------------------------------------
	private static void thunderstorm(ServerLevel level, ServerPlayer owner, Vec3 center) {
		int strikes = Math.max(1, AbilityConfig.thunderDurationTicks / AbilityConfig.thunderIntervalTicks);
		for (int i = 0; i < strikes; i++) { // hard cap = duration / interval (8 by default)
			long at = tick + (long) i * AbilityConfig.thunderIntervalTicks;
			if (i == 0) strike(level, owner, center);
			else schedule(at, () -> strike(level, owner, center));
		}
	}

	private static void strike(ServerLevel level, ServerPlayer owner, Vec3 center) {
		if (owner.isRemoved() || !owner.isAlive()) return;
		double safe2 = AbilityConfig.thunderSafeRadius * AbilityConfig.thunderSafeRadius;
		for (int attempt = 0; attempt < 6; attempt++) {
			double ang = level.getRandom().nextDouble() * Math.PI * 2;
			double dist = level.getRandom().nextDouble() * AbilityConfig.thunderRadius;
			double x = center.x + Math.cos(ang) * dist;
			double z = center.z + Math.sin(ang) * dist;
			if (owner.distanceToSqr(x, owner.getY(), z) < safe2) continue; // never strike the thrower
			spawnBolt(level, owner, x, center.y, z);
			return;
		}
	}

	private static void spawnBolt(ServerLevel level, ServerPlayer owner, double x, double y, double z) {
		// visual-only bolt (sound + flash, no fire, no random damage) -> damage is applied manually
		LightningBolt bolt = new LightningBolt(EntityType.LIGHTNING_BOLT, level);
		bolt.setPos(x, y, z);
		bolt.setVisualOnly(true);
		level.addFreshEntity(bolt);

		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, x, y + 0.5, z, 30, 0.6, 0.8, 0.6, 0.3);
		level.playSound(null, x, y, z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.WEATHER, 1.0f, 1.0f);

		double r = 2.5;
		AABB box = new AABB(x - r, y - r, z - r, x + r, y + r, z + r);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box,
				e -> e != owner && e.isAlive() && !e.isSpectator())) {
			e.hurtServer(level, level.damageSources().lightningBolt(), AbilityConfig.thunderDamage);
			e.igniteForSeconds(4.0f);
		}
	}

	// ---- 2. ULTIMATE EFFECT ------------------------------------------------------------------
	private static void ultimateEffect(ServerLevel level, ServerPlayer target) {
		int d = AbilityConfig.effectDurationTicks;
		// all three applied in the same call = simultaneously
		target.addEffect(new MobEffectInstance(MobEffects.SPEED, d, 1), null);          // Speed II
		target.addEffect(new MobEffectInstance(MobEffects.JUMP_BOOST, d, 1), null);     // Jump Boost II
		target.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, d, 0), null);   // Invisibility
		level.sendParticles(ParticleTypes.END_ROD, target.getX(), target.getY() + 1.0, target.getZ(), 20, 0.4, 0.6, 0.4, 0.05);
		level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1.0f, 1.2f);
	}

	// ---- 3. OBSIDIAN CAGE --------------------------------------------------------------------
	private static void obsidianCage(ServerLevel level, Entity target) {
		CageManager.build(level, target, AbilityConfig.cageDurationTicks);
		level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.ANVIL_PLACE, SoundSource.BLOCKS, 1.0f, 0.8f);
	}

	// ---- 4. DIVINE HEALING -------------------------------------------------------------------
	private static void divineHealing(ServerLevel level, ServerPlayer owner) {
		owner.heal(AbilityConfig.healAmount);                                              // 8 HP = 4 hearts
		owner.addEffect(new MobEffectInstance(MobEffects.REGENERATION, AbilityConfig.regenTicks, 1), null);   // Regen II
		owner.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, AbilityConfig.absorptionTicks, 0), null); // Absorption I
		level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, owner.getX(), owner.getY() + 1.0, owner.getZ(), 40, 0.5, 0.8, 0.5, 0.3);
		level.playSound(null, owner.getX(), owner.getY(), owner.getZ(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1.0f, 1.0f);
		level.playSound(null, owner.getX(), owner.getY(), owner.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0f, 1.4f);
	}

	// ---- 5. WIND BLAST -----------------------------------------------------------------------
	private static void windBlast(ServerLevel level, ServerPlayer owner, Vec3 c) {
		double r = AbilityConfig.windRadius;
		AABB box = new AABB(c.x - r, c.y - r, c.z - r, c.x + r, c.y + r, c.z + r);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box,
				e -> e != owner && e.isAlive() && !e.isSpectator())) {   // thrower is never launched
			double dist = Math.sqrt(e.distanceToSqr(c.x, c.y, c.z));
			if (dist > r) continue;
			double falloff = 1.0 - 0.6 * (dist / r);
			// LivingEntity.knockback pushes away from the point given as (x, z)
			e.knockback(AbilityConfig.windKnockback * falloff, c.x - e.getX(), c.z - e.getZ());
		}
		level.playSound(null, c.x, c.y, c.z, SoundEvents.ENDER_DRAGON_FLAP, SoundSource.PLAYERS, 2.0f, 0.7f);
		level.playSound(null, c.x, c.y, c.z, SoundEvents.PHANTOM_FLAP, SoundSource.PLAYERS, 1.5f, 0.6f);
		level.sendParticles(ParticleTypes.POOF, c.x, c.y, c.z, 25, 0.5, 0.3, 0.5, 0.15);

		// expanding shockwave ring: 8 steps, one per tick
		final int steps = 8;
		for (int i = 1; i <= steps; i++) {
			final double ringR = r * i / steps;
			schedule(tick + i, () -> ring(level, c, ringR));
		}
	}

	private static void ring(ServerLevel level, Vec3 c, double radius) {
		int points = Math.min(48, Math.max(16, (int) (radius * 6)));
		for (int p = 0; p < points; p++) {
			double a = (Math.PI * 2 * p) / points;
			level.sendParticles(ParticleTypes.CLOUD,
					c.x + Math.cos(a) * radius, c.y + 0.2, c.z + Math.sin(a) * radius,
					1, 0.0, 0.0, 0.0, 0.0);
		}
	}
}
