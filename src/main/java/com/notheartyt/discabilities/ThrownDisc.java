package com.notheartyt.discabilities;

import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;

/**
 * The flying disc: straight flight without gravity, pierces every mob in its path, ricochets off
 * blocks, then curves back to the thrower. All logic runs on the server; the client only follows
 * the position/velocity packets (so it is rendered like a thrown item).
 */
public class ThrownDisc extends ThrowableItemProjectile {
	public static final double SPEED = 1.5;
	private static final int BASE_FLIGHT_TICKS = 14;   // ~21 blocks before turning around
	private static final int FLIGHT_TICKS_PER_BOUNCE = 6;
	private static final int MAX_LIFE_TICKS = 240;
	private static final double CATCH_DISTANCE = 1.4;

	private boolean returning = false;
	private int bounces = 0;
	private int flightTicks = 0;
	private int life = 0;
	private boolean abilityHandled = false; // one ability attempt per thrown disc
	private final Set<Integer> hitThisLeg = new HashSet<>();

	public ThrownDisc(EntityType<? extends ThrownDisc> type, Level level) {
		super(type, level);
	}

	public ThrownDisc(Level level, LivingEntity owner, ItemStack stack) {
		super(ModItems.THROWN_DISC, owner, level, stack);
	}

	@Override
	protected Item getDefaultItem() {
		return ModItems.COPPER_DISC;
	}

	@Override
	protected double getDefaultGravity() {
		return 0.0; // flies flat
	}

	@Override
	public boolean isPickable() {
		return false;
	}

	@Override
	public void tick() {
		if (this.level() instanceof ServerLevel serverLevel) {
			serverTick(serverLevel);
		} else {
			super.tick(); // client: follow the motion sent by the server
		}
	}

	private void serverTick(ServerLevel level) {
		DiscAbility ability = DiscAbility.fromStack(this.getItem());
		if (ability == null) {
			this.discard();
			return;
		}
		if (!(this.getOwner() instanceof ServerPlayer owner) || !owner.isAlive() || owner.level() != level) {
			dropItem(level);
			return;
		}

		this.baseTick();
		life++;
		if (life > MAX_LIFE_TICKS) {
			dropItem(level);
			return;
		}

		Vec3 pos = this.position();
		Vec3 vel;
		if (returning) {
			Vec3 target = owner.position().add(0.0, owner.getBbHeight() * 0.6, 0.0);
			Vec3 toOwner = target.subtract(pos);
			double dist = toOwner.length();
			if (dist < CATCH_DISTANCE) {
				catchDisc(level, owner);
				return;
			}
			vel = toOwner.scale(SPEED * 1.15 / dist);
		} else {
			vel = this.getDeltaMovement();
			flightTicks++;
			if (flightTicks > BASE_FLIGHT_TICKS) {
				returning = true;
				hitThisLeg.clear();
			}
		}

		Vec3 next = pos.add(vel);
		if (!returning) {
			BlockHitResult hit = level.clip(new ClipContext(pos, next,
					ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
			if (hit.getType() == HitResult.Type.BLOCK) {
				Direction d = hit.getDirection();
				Vec3 normal = new Vec3(d.getStepX(), d.getStepY(), d.getStepZ());
				next = hit.getLocation().add(normal.scale(0.3));
				vel = onBlockContact(level, owner, ability, hit, normal, vel);
			}
		}

		damageAlong(level, owner, ability, pos, next);

		this.setPos(next);
		this.setDeltaMovement(vel);
	}

	/** wall / floor / ceiling contact: trigger the ability once, then bounce or start returning. */
	private Vec3 onBlockContact(ServerLevel level, ServerPlayer owner, DiscAbility ability,
			BlockHitResult hit, Vec3 normal, Vec3 vel) {
		if (!abilityHandled) {
			AbilityManager.Result r = AbilityManager.onBlockHit(level, owner, this.getItem(), hit.getLocation());
			if (r != AbilityManager.Result.NOT_APPLICABLE) abilityHandled = true;
		}
		Vec3 at = hit.getLocation();
		level.playSound(null, at.x, at.y, at.z, SoundEvents.ANVIL_PLACE, SoundSource.PLAYERS, 0.4f, 1.9f);

		bounces++;
		if (bounces > ability.maxBounces) {
			returning = true;
			hitThisLeg.clear();
			return vel;
		}
		hitThisLeg.clear(); // after a bounce it may hit the same mobs again
		flightTicks = Math.max(0, flightTicks - FLIGHT_TICKS_PER_BOUNCE);
		return vel.subtract(normal.scale(2.0 * vel.dot(normal))).scale(0.95);
	}

	/** damages every living entity the disc passes through (each only once per leg). */
	private void damageAlong(ServerLevel level, ServerPlayer owner, DiscAbility ability, Vec3 from, Vec3 to) {
		AABB box = new AABB(from, to).inflate(0.45);
		for (Entity e : level.getEntities(this, box,
				t -> t instanceof LivingEntity && t != owner && t.isAlive() && !t.isSpectator())) {
			if (!hitThisLeg.add(e.getId())) continue;
			e.hurtServer(level, level.damageSources().thrown(this, owner), ability.damage);
			if (!abilityHandled) {
				AbilityManager.Result r = AbilityManager.onEntityHit(level, owner, this.getItem(), e);
				if (r != AbilityManager.Result.NOT_APPLICABLE) abilityHandled = true;
			}
		}
	}

	/** back at the thrower: costs 1 durability, goes into the inventory (or drops at the feet). */
	private void catchDisc(ServerLevel level, ServerPlayer owner) {
		ItemStack stack = this.getItem().copy();
		stack.setDamageValue(stack.getDamageValue() + 1);
		if (stack.getDamageValue() < stack.getMaxDamage()) {
			level.playSound(null, owner.getX(), owner.getY(), owner.getZ(),
					SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.3f, 2.0f);
			if (!owner.getInventory().add(stack)) owner.drop(stack, false);
		}
		this.discard();
	}

	/** owner gone / timeout: drop the disc where it is, no durability lost. */
	private void dropItem(ServerLevel level) {
		level.addFreshEntity(new ItemEntity(level, this.getX(), this.getY(), this.getZ(), this.getItem().copy()));
		this.discard();
	}
}
