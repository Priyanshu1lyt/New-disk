package com.notheartyt.discabilities.mixin;

import com.notheartyt.discabilities.AbilityManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Hooks into the ORIGINAL ThrownDisc without changing its flight, ricochet, return or hover code.
 * Target is given by name, so the original mod is not needed at compile time.
 */
@Mixin(targets = "net.throwingdiscs.entity.ThrownDisc")
public abstract class ThrownDiscMixin extends Projectile {

	/** one ability attempt per thrown disc entity -> no duplicate triggers from a single projectile */
	@Unique
	private boolean tda$handled = false;

	protected ThrownDiscMixin(EntityType<? extends Projectile> type, Level level) {
		super(type, level);
	}

	@Shadow
	public abstract ItemStack getDiscItem();

	/** private boolean hitEntity(Entity target, boolean returning): runs after the original damage code. */
	@Inject(method = "hitEntity(Lnet/minecraft/world/entity/Entity;Z)Z", at = @At("RETURN"))
	private void tda$afterEntityHit(Entity target, boolean returning, CallbackInfoReturnable<Boolean> cir) {
		if (tda$handled || !(this.level() instanceof ServerLevel serverLevel)) return;
		AbilityManager.Result r = AbilityManager.onEntityHit(serverLevel, this.getOwner(), this.getDiscItem(), target);
		if (r != AbilityManager.Result.NOT_APPLICABLE) tda$handled = true;
	}

	/** private void onBlockContact(BlockHitResult hit, Vec3 forward): wall / floor / ceiling contact. */
	@Inject(method = "onBlockContact(Lnet/minecraft/world/phys/BlockHitResult;Lnet/minecraft/world/phys/Vec3;)V", at = @At("HEAD"))
	private void tda$onBlockContact(BlockHitResult hit, Vec3 forward, CallbackInfo ci) {
		if (tda$handled || !(this.level() instanceof ServerLevel serverLevel)) return;
		AbilityManager.Result r = AbilityManager.onBlockHit(serverLevel, this.getOwner(), this.getDiscItem(), hit.getLocation());
		if (r != AbilityManager.Result.NOT_APPLICABLE) tda$handled = true;
	}
}
