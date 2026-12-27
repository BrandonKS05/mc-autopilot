package dev.brandon.autopilot;

import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

import java.util.*;

/**
 * What the seed knows. In single-player the game itself can be asked where any structure or biome is,
 * which gives the same answers as the seed tools without having to crack or type in a seed.
 */
final class Knowledge {
	static final Map<String, List<String>> OVERWORLD = new LinkedHashMap<>(), NETHER = new LinkedHashMap<>();
	static {
		OVERWORLD.put("village", List.of("village_plains", "village_desert", "village_savanna", "village_snowy", "village_taiga"));
		OVERWORLD.put("stronghold", List.of("stronghold"));
		OVERWORLD.put("ruined_portal", List.of("ruined_portal", "ruined_portal_desert", "ruined_portal_jungle", "ruined_portal_swamp", "ruined_portal_mountain"));
		OVERWORLD.put("shipwreck", List.of("shipwreck", "shipwreck_beached"));
		OVERWORLD.put("trial_chambers", List.of("trial_chambers"));
		OVERWORLD.put("ancient_city", List.of("ancient_city"));
		NETHER.put("fortress", List.of("fortress"));
		NETHER.put("bastion", List.of("bastion_remnant"));
	}
	static final List<String> BIOMES = List.of("plains", "forest", "desert", "savanna", "taiga", "swamp", "cherry_grove", "mushroom_fields", "warm_ocean");

	static BlockPos structure(ServerLevel level, List<String> ids, BlockPos from) {
		var reg = level.registryAccess().lookupOrThrow(Registries.STRUCTURE);
		List<Holder<net.minecraft.world.level.levelgen.structure.Structure>> want = new ArrayList<>();
		for (String id : ids) reg.get(net.minecraft.resources.ResourceKey.create(Registries.STRUCTURE, Identifier.withDefaultNamespace(id))).ifPresent(want::add);
		if (want.isEmpty()) return null;
		var hit = level.getChunkSource().getGenerator().findNearestMapStructure(level, HolderSet.direct(want), from, 100, false);
		return hit == null ? null : hit.getFirst();
	}

	static BlockPos biome(ServerLevel level, String id, BlockPos from) {
		var key = net.minecraft.resources.ResourceKey.create(Registries.BIOME, Identifier.withDefaultNamespace(id));
		var hit = level.findClosestBiome3d(h -> h.is(key), from, 6400, 32, 64);
		return hit == null ? null : hit.getFirst();
	}

	/** Runs one lookup per server task so the world keeps ticking in between. */
	static Map<String, String> survey(MinecraftServer server, BlockPos from) {
		Map<String, String> out = new LinkedHashMap<>();
		out.put("seed", String.valueOf(server.overworld().getSeed()));
		OVERWORLD.forEach((n, ids) -> put(out, n, server.submit(() -> structure(server.overworld(), ids, from)).join()));
		ServerLevel nether = server.getLevel(Level.NETHER);
		BlockPos nf = new BlockPos(from.getX() / 8, 64, from.getZ() / 8);
		if (nether != null) NETHER.forEach((n, ids) -> put(out, "nether:" + n, server.submit(() -> structure(nether, ids, nf)).join()));
		for (String b : BIOMES) put(out, "biome:" + b, server.submit(() -> biome(server.overworld(), b, from)).join());
		return out;
	}
	private static void put(Map<String, String> m, String k, BlockPos p) { m.put(k, p == null ? "none found" : p.getX() + " " + p.getZ()); }
}
