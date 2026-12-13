package com.notheartyt.discabilities;

import net.minecraft.world.item.ItemStack;

/**
 * One ability per disc item. Order: Thunderstorm, Ultimate Effect, Obsidian Cage,
 * Divine Healing, Wind Blast  ->  copper, iron, gold, diamond, netherite.
 * Also holds the basic throw stats of each disc.
 */
public enum DiscAbility {
	//             item id                  display name            block?  damage  durability  bounces
	THUNDERSTORM("copper_throwing_disc",    "Thunder Disc",          true,   5.0f,   180,        2),
	ULTIMATE_EFFECT("iron_throwing_disc",   "Ultimate Effect Disc",  false,  6.0f,   250,        3),
	OBSIDIAN_CAGE("gold_throwing_disc",     "Obsidian Cage Disc",    false,  5.0f,   60,         4),
	DIVINE_HEALING("diamond_throwing_disc", "Divine Healing Disc",   true,   8.0f,   900,        3),
	WIND_BLAST("netherite_throwing_disc",   "Wind Blast Disc",       true,   10.0f,  1200,       4);

	public final String itemName;
	public final String displayName;
	/** true = may also trigger when the disc hits a block (when no entity was hit yet). */
	public final boolean triggersOnBlock;
	public final float damage;
	public final int durability;
	public final int maxBounces;

	DiscAbility(String itemName, String displayName, boolean triggersOnBlock, float damage, int durability, int maxBounces) {
		this.itemName = itemName;
		this.displayName = displayName;
		this.triggersOnBlock = triggersOnBlock;
		this.damage = damage;
		this.durability = durability;
		this.maxBounces = maxBounces;
	}

	public int cooldownTicks() {
		return AbilityConfig.cooldownSeconds[ordinal()] * 20;
	}

	/** The ability of a disc item stack, or null if the stack is not one of our discs. */
	public static DiscAbility fromStack(ItemStack stack) {
		if (stack == null || stack.isEmpty()) return null;
		return stack.getItem() instanceof DiscItem disc ? disc.ability : null;
	}
}
