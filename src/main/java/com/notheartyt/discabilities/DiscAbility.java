package com.notheartyt.discabilities;

import net.minecraft.world.item.ItemStack;

/**
 * One ability per EXISTING Throwing Disc item (no new items are registered).
 * Order matches the request: Thunderstorm, Ultimate Effect, Obsidian Cage,
 * Divine Healing, Wind Blast  ->  copper, iron, gold, diamond, netherite.
 */
public enum DiscAbility {
	THUNDERSTORM("copper_throwing_disc", "Thunder Disc", true),
	ULTIMATE_EFFECT("iron_throwing_disc", "Ultimate Effect Disc", false),
	OBSIDIAN_CAGE("gold_throwing_disc", "Obsidian Cage Disc", false),
	DIVINE_HEALING("diamond_throwing_disc", "Divine Healing Disc", true),
	WIND_BLAST("netherite_throwing_disc", "Wind Blast Disc", true);

	public final String itemName;
	public final String displayName;
	/** true = may also trigger when the disc hits a block (when no entity was hit yet). */
	public final boolean triggersOnBlock;

	DiscAbility(String itemName, String displayName, boolean triggersOnBlock) {
		this.itemName = itemName;
		this.displayName = displayName;
		this.triggersOnBlock = triggersOnBlock;
	}

	public int cooldownTicks() {
		return AbilityConfig.cooldownSeconds[ordinal()] * 20;
	}

	/** Matches by description id ("item.throwing_discs.copper_throwing_disc"). */
	public static DiscAbility fromStack(ItemStack stack) {
		if (stack == null || stack.isEmpty()) return null;
		String id = stack.getItem().getDescriptionId();
		for (DiscAbility a : values()) {
			if (id.equals("item.throwing_discs." + a.itemName)) return a;
		}
		return null;
	}
}
