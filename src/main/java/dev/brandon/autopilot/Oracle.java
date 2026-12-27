package dev.brandon.autopilot;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.RandomSequence;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

import java.util.*;

/**
 * Knows what a mob will drop before it dies. Every loot table draws from its own random stream, and that stream
 * depends only on the world seed, the table's name and how often it was used. This runs the game's own loot code on
 * a copy of the stream, so looking ahead uses nothing up.
 */
final class Oracle {
	/** Drops of the next n kills of this mob if this player swung swords with these Looting levels in turn. Call on the server thread. */
	static List<String> kills(ServerPlayer by, EntityType<?> type, int n, int... looting) {
		ServerLevel level = by.level();
		MinecraftServer server = level.getServer();
		var key = type.getDefaultLootTable().orElseThrow();
		Entity mob = type.create(level, EntitySpawnReason.COMMAND);   // never added to the world
		var killer = EntityTypes.ZOMBIE.create(level, EntitySpawnReason.COMMAND);   // stands in for the player so their hands stay as they are
		LootParams params = new LootParams.Builder(level)
				.withParameter(LootContextParams.THIS_ENTITY, mob)
				.withParameter(LootContextParams.ORIGIN, by.position())
				.withParameter(LootContextParams.DAMAGE_SOURCE, level.damageSources().playerAttack(by))
				.withParameter(LootContextParams.ATTACKING_ENTITY, killer)
				.withParameter(LootContextParams.DIRECT_ATTACKING_ENTITY, killer)
				.withParameter(LootContextParams.LAST_DAMAGE_PLAYER, by)
				.withLuck(by.getLuck())
				.create(LootContextParamSets.ENTITY);
		var table = server.reloadableRegistries().getLootTable(key);
		RandomSource stream = copy(server, key.identifier());
		List<String> out = new ArrayList<>();
		for (int i = 0; i < n; i++) {
			killer.setItemInHand(InteractionHand.MAIN_HAND, sword(level, looting[i % looting.length]));
			StringJoiner drops = new StringJoiner("+");
			for (ItemStack s : table.getRandomItems(params, stream)) if (!s.isEmpty()) drops.add(name(s));
			out.add(drops.toString());
		}
		return out;
	}

	/**
	 * The experiment behind findings/01: spawns real mobs, kills them one by one and reports what fell on the ground.
	 * This does use up the stream. Level -1 means the mob dies without a player's help.
	 */
	static List<String> realKills(ServerPlayer by, EntityType<? extends LivingEntity> type, int... looting) {
		ServerLevel level = by.level();
		ItemStack held = by.getMainHandItem();
		List<String> out = new ArrayList<>();
		for (int l : looting) {
			LivingEntity mob = type.create(level, EntitySpawnReason.COMMAND);
			mob.setPos(by.getX(), by.getY() + 1, by.getZ());
			level.addFreshEntity(mob);
			by.setItemInHand(InteractionHand.MAIN_HAND, sword(level, Math.max(l, 0)));
			mob.hurtServer(level, l < 0 ? level.damageSources().generic() : level.damageSources().playerAttack(by), 10_000);
			StringJoiner drops = new StringJoiner("+");
			level.getEntitiesOfClass(ItemEntity.class, mob.getBoundingBox().inflate(3)).stream().sorted(Comparator.comparingInt(Entity::getId)).forEach(e -> {
				drops.add(name(e.getItem()));
				e.discard();
			});
			mob.discard();
			out.add(drops.toString());
		}
		by.setItemInHand(InteractionHand.MAIN_HAND, held);
		return out;
	}

	private static String name(ItemStack s) { return s.getCount() + " " + BuiltInRegistries.ITEM.getKey(s.getItem()).getPath(); }

	private static ItemStack sword(ServerLevel level, int looting) {
		ItemStack sword = new ItemStack(Items.IRON_SWORD);
		if (looting > 0) sword.enchant(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.LOOTING), looting);
		return sword;
	}

	/** 1 = the very next kill; 0 = not within n. */
	static int killsUntil(List<String> kills, String item) {
		for (int i = 0; i < kills.size(); i++) if (kills.get(i).contains(" " + item)) return i + 1;
		return 0;
	}

	private static RandomSource copy(MinecraftServer server, Identifier id) {
		RandomSequence[] live = {null};
		server.getRandomSequences().forAllSequences((k, s) -> { if (k.equals(id)) live[0] = s; });
		if (live[0] == null) return new RandomSequence(server.overworld().getSeed(), id).random();   // not used yet
		var saved = RandomSequence.CODEC.encodeStart(NbtOps.INSTANCE, live[0]).getOrThrow();
		return RandomSequence.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow().random();
	}
}
