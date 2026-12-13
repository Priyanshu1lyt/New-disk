package com.notheartyt.discabilities;

import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;

/** Registers the 5 discs and the thrown-disc entity. */
public final class ModItems {
	private ModItems() {}

	public static Item COPPER_DISC;
	public static Item IRON_DISC;
	public static Item GOLD_DISC;
	public static Item DIAMOND_DISC;
	public static Item NETHERITE_DISC;
	public static EntityType<ThrownDisc> THROWN_DISC;

	private static Item registerDisc(DiscAbility ability) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM,
				Identifier.fromNamespaceAndPath(DiscAbilitiesMod.MOD_ID, ability.itemName));
		Item.Properties props = new Item.Properties().setId(key).durability(ability.durability);
		return Registry.register(BuiltInRegistries.ITEM, key, new DiscItem(props, ability));
	}

	public static void init() {
		ResourceKey<EntityType<?>> entityKey = ResourceKey.create(Registries.ENTITY_TYPE,
				Identifier.fromNamespaceAndPath(DiscAbilitiesMod.MOD_ID, "thrown_disc"));
		THROWN_DISC = Registry.register(BuiltInRegistries.ENTITY_TYPE, entityKey,
				EntityType.Builder.<ThrownDisc>of(ThrownDisc::new, MobCategory.MISC)
						.sized(0.5f, 0.5f)
						.clientTrackingRange(8)
						.updateInterval(1)
						.build(entityKey));

		COPPER_DISC = registerDisc(DiscAbility.THUNDERSTORM);
		IRON_DISC = registerDisc(DiscAbility.ULTIMATE_EFFECT);
		GOLD_DISC = registerDisc(DiscAbility.OBSIDIAN_CAGE);
		DIAMOND_DISC = registerDisc(DiscAbility.DIVINE_HEALING);
		NETHERITE_DISC = registerDisc(DiscAbility.WIND_BLAST);

		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.COMBAT).register(output -> {
			output.accept(COPPER_DISC);
			output.accept(IRON_DISC);
			output.accept(GOLD_DISC);
			output.accept(DIAMOND_DISC);
			output.accept(NETHERITE_DISC);
		});
	}
}
