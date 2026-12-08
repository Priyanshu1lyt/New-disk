package com.notheartyt.discabilities;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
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
		LOG.info("Throwing Discs: Abilities loaded");
	}
}
