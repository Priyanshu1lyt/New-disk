package com.notheartyt.discabilities;

import com.mojang.brigadier.arguments.BoolArgumentType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Addon for the Throwing Discs mod. It does NOT replace any original class; it only
 * listens to hits through {@link com.notheartyt.discabilities.mixin.ThrownDiscMixin}.
 */
public class DiscAbilitiesMod implements ModInitializer {
	public static final String MOD_ID = "throwing_discs_abilities";
	public static final Logger LOG = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		AbilityConfig.load();
		ServerTickEvents.END_SERVER_TICK.register(server -> AbilityManager.tick());
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			CageManager.restoreAll();
			AbilityManager.reset();
		});
		// /discabilities cooldown <true|false>  (admins only) -> turns ALL ability cooldowns on/off
		CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) ->
				dispatcher.register(Commands.literal("discabilities")
						.requires(Commands.hasPermission(Commands.LEVEL_ADMINS))
						.then(Commands.literal("cooldown")
								.then(Commands.argument("enabled", BoolArgumentType.bool())
										.executes(ctx -> {
											boolean on = BoolArgumentType.getBool(ctx, "enabled");
											AbilityConfig.cooldownsEnabled = on;
											AbilityConfig.save();
											ctx.getSource().sendSuccess(() -> Component.literal(
													"Disc ability cooldowns: " + (on ? "ON" : "OFF")), true);
											return 1;
										})))));
		LOG.info("Throwing Discs: Abilities loaded");
	}
}
