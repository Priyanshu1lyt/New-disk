package com.notheartyt.discabilities;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Tiny properties-file config: config/throwing_discs_abilities.properties */
public final class AbilityConfig {
	private AbilityConfig() {}

	/** master switch: false = abilities have no cooldown at all */
	public static boolean cooldownsEnabled = true;

	/** seconds, indexed by DiscAbility ordinal */
	public static int[] cooldownSeconds = {30, 45, 60, 45, 35};

	public static int thunderDurationTicks = 80;      // 4 seconds
	public static int thunderIntervalTicks = 10;
	public static double thunderRadius = 5.0;
	public static double thunderSafeRadius = 3.0;      // no strike this close to the thrower
	public static float thunderDamage = 5.0f;

	public static int effectDurationTicks = 400;       // 20 seconds

	public static int cageDurationTicks = 200;         // 10 seconds

	public static float healAmount = 8.0f;             // 4 hearts
	public static int regenTicks = 100;                // 5 seconds, Regeneration II
	public static int absorptionTicks = 200;           // 10 seconds, Absorption I

	public static double windRadius = 8.0;
	public static double windKnockback = 1.6;

	public static void load() {
		Path path = FabricLoader.getInstance().getConfigDir().resolve("throwing_discs_abilities.properties");
		Properties p = new Properties();
		if (Files.exists(path)) {
			try (InputStream in = Files.newInputStream(path)) {
				p.load(in);
			} catch (IOException e) {
				DiscAbilitiesMod.LOG.warn("Could not read config, using defaults", e);
			}
		}
		cooldownsEnabled = Boolean.parseBoolean(p.getProperty("cooldowns_enabled", String.valueOf(cooldownsEnabled)).trim());
		for (DiscAbility a : DiscAbility.values()) {
			cooldownSeconds[a.ordinal()] = Math.max(0, getInt(p, "cooldown_seconds." + a.name().toLowerCase(), cooldownSeconds[a.ordinal()]));
		}
		thunderDurationTicks = getInt(p, "thunder.duration_ticks", thunderDurationTicks);
		thunderIntervalTicks = Math.max(1, getInt(p, "thunder.interval_ticks", thunderIntervalTicks));
		thunderRadius = getDouble(p, "thunder.radius", thunderRadius);
		thunderSafeRadius = getDouble(p, "thunder.safe_radius_around_thrower", thunderSafeRadius);
		thunderDamage = (float) getDouble(p, "thunder.damage", thunderDamage);
		effectDurationTicks = getInt(p, "effect.duration_ticks", effectDurationTicks);
		cageDurationTicks = getInt(p, "cage.duration_ticks", cageDurationTicks);
		healAmount = (float) getDouble(p, "healing.amount", healAmount);
		regenTicks = getInt(p, "healing.regeneration_ticks", regenTicks);
		absorptionTicks = getInt(p, "healing.absorption_ticks", absorptionTicks);
		windRadius = getDouble(p, "wind.radius", windRadius);
		windKnockback = getDouble(p, "wind.knockback", windKnockback);

		save(); // write back so every option is visible/editable
	}

	public static void save() {
		Path path = FabricLoader.getInstance().getConfigDir().resolve("throwing_discs_abilities.properties");
		Properties out = new Properties();
		out.setProperty("cooldowns_enabled", String.valueOf(cooldownsEnabled));
		for (DiscAbility a : DiscAbility.values()) {
			out.setProperty("cooldown_seconds." + a.name().toLowerCase(), String.valueOf(cooldownSeconds[a.ordinal()]));
		}
		out.setProperty("thunder.duration_ticks", String.valueOf(thunderDurationTicks));
		out.setProperty("thunder.interval_ticks", String.valueOf(thunderIntervalTicks));
		out.setProperty("thunder.radius", String.valueOf(thunderRadius));
		out.setProperty("thunder.safe_radius_around_thrower", String.valueOf(thunderSafeRadius));
		out.setProperty("thunder.damage", String.valueOf(thunderDamage));
		out.setProperty("effect.duration_ticks", String.valueOf(effectDurationTicks));
		out.setProperty("cage.duration_ticks", String.valueOf(cageDurationTicks));
		out.setProperty("healing.amount", String.valueOf(healAmount));
		out.setProperty("healing.regeneration_ticks", String.valueOf(regenTicks));
		out.setProperty("healing.absorption_ticks", String.valueOf(absorptionTicks));
		out.setProperty("wind.radius", String.valueOf(windRadius));
		out.setProperty("wind.knockback", String.valueOf(windKnockback));
		try (OutputStream os = Files.newOutputStream(path)) {
			out.store(os, "Throwing Discs: Abilities (copper=thunder, iron=effect, gold=cage, diamond=healing, netherite=wind)");
		} catch (IOException e) {
			DiscAbilitiesMod.LOG.warn("Could not write config", e);
		}
	}

	private static int getInt(Properties p, String key, int def) {
		try {
			return Integer.parseInt(p.getProperty(key, String.valueOf(def)).trim());
		} catch (NumberFormatException e) {
			return def;
		}
	}

	private static double getDouble(Properties p, String key, double def) {
		try {
			return Double.parseDouble(p.getProperty(key, String.valueOf(def)).trim());
		} catch (NumberFormatException e) {
			return def;
		}
	}
}
