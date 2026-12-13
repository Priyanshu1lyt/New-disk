package com.notheartyt.discabilities;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** A throwable disc. Right-click throws it; the thrown entity does the flying, bouncing and returning. */
public class DiscItem extends Item {
	public final DiscAbility ability;

	public DiscItem(Properties properties, DiscAbility ability) {
		super(properties);
		this.ability = ability;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (level instanceof ServerLevel serverLevel) {
			ThrownDisc disc = new ThrownDisc(serverLevel, player, stack.copyWithCount(1));
			Vec3 look = player.getLookAngle();
			disc.setDeltaMovement(look.scale(ThrownDisc.SPEED));
			serverLevel.addFreshEntity(disc);
			serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
					SoundEvents.ENDER_DRAGON_FLAP, SoundSource.PLAYERS, 0.5f, 2.0f);
			stack.shrink(1); // the disc flies back into the inventory when it returns
		}
		return InteractionResult.SUCCESS;
	}
}
