package com.notheartyt.discabilities;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Temporary obsidian cages.
 * - Only air / replaceable blocks (grass, water, snow...) are turned into obsidian, so real terrain
 *   and block entities (chests etc.) are never touched or destroyed.
 * - The ORIGINAL state of each changed block is stored and put back when the cage expires.
 * - Overlapping cages share blocks: the first cage's original state is kept and the expiry is extended.
 */
final class CageManager {
	private CageManager() {}

	private record Key(ResourceKey<Level> dimension, long pos) {}

	private static final class Entry {
		final ServerLevel level;
		final BlockPos pos;
		final BlockState original;
		long expiresAt;

		Entry(ServerLevel level, BlockPos pos, BlockState original, long expiresAt) {
			this.level = level;
			this.pos = pos;
			this.original = original;
			this.expiresAt = expiresAt;
		}
	}

	private static final Map<Key, Entry> ACTIVE = new HashMap<>();

	static void build(ServerLevel level, Entity target, int durationTicks) {
		BlockPos c = target.blockPosition();
		int height = Math.max(2, Mth.ceil(target.getBbHeight()));
		long expiresAt = AbilityManager.now() + durationTicks;

		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				for (int dy = -1; dy <= height; dy++) {
					boolean shell = dy == -1 || dy == height || Math.abs(dx) == 1 || Math.abs(dz) == 1;
					if (!shell) continue;
					place(level, c.offset(dx, dy, dz), expiresAt);
				}
			}
		}
	}

	private static void place(ServerLevel level, BlockPos pos, long expiresAt) {
		if (!level.hasChunkAt(pos)) return;
		Key key = new Key(level.dimension(), pos.asLong());
		Entry existing = ACTIVE.get(key);
		if (existing != null) {
			// overlapping cage: keep the first original state, just extend the lifetime
			if (expiresAt > existing.expiresAt) existing.expiresAt = expiresAt;
			return;
		}
		BlockState state = level.getBlockState(pos);
		if (!(state.isAir() || state.canBeReplaced())) return; // already solid: acts as a wall, never replaced
		BlockPos immutable = pos.immutable();
		if (level.setBlock(immutable, Blocks.OBSIDIAN.defaultBlockState(), Block.UPDATE_ALL)) {
			Entry entry = new Entry(level, immutable, state, expiresAt);
			ACTIVE.put(key, entry);
			AbilityManager.schedule(expiresAt, () -> expire(key));
		}
	}

	private static void expire(Key key) {
		Entry e = ACTIVE.get(key);
		if (e == null) return;
		long now = AbilityManager.now();
		if (e.expiresAt > now) { // extended by an overlapping cage
			AbilityManager.schedule(e.expiresAt, () -> expire(key));
			return;
		}
		if (!e.level.hasChunkAt(e.pos)) { // chunk unloaded: try again a bit later
			AbilityManager.schedule(now + 100, () -> expire(key));
			return;
		}
		restore(e);
		ACTIVE.remove(key);
	}

	private static void restore(Entry e) {
		// only restore if it is still our obsidian (somebody may have changed the block meanwhile)
		if (e.level.getBlockState(e.pos).is(Blocks.OBSIDIAN)) {
			e.level.setBlock(e.pos, e.original, Block.UPDATE_ALL);
		}
	}

	/** Called when the server stops so no cage block is left behind. */
	static void restoreAll() {
		List<Entry> all = new ArrayList<>(ACTIVE.values());
		for (Entry e : all) {
			if (e.level.hasChunkAt(e.pos)) restore(e);
		}
		ACTIVE.clear();
	}
}
