package dev.brandon.autopilot;

import baritone.api.BaritoneAPI;
import baritone.api.IBaritone;
import baritone.api.pathing.goals.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.*;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Plays the game as a ladder of goals: each round it does the first one that isn't met yet, so dying or losing
 * something simply sends it back down to whatever is missing. Runs on its own thread and hops onto the game
 * thread for every look or action.
 */
final class Brain extends Thread {
	private static final class Stopped extends RuntimeException {}
	private static final class Failed extends RuntimeException { Failed(String m) { super(m); } }
	private record Rung(String name, BooleanSupplier done, Runnable act) {}

	private final Minecraft mc;
	private final IBaritone bari = BaritoneAPI.getProvider().getPrimaryBaritone();
	private final Journal journal;
	private final Set<String> reached = new HashSet<>();
	private final long began = System.currentTimeMillis();
	private volatile boolean running = true;
	private volatile String doing = "starting";
	private BlockPos deathPos; private long deathAt; private int deaths, wander;

	Brain(Minecraft mc) {
		super("autopilot");
		setDaemon(true);
		this.mc = mc;
		try { journal = new Journal(mc.gameDirectory.toPath().resolve("autopilot").resolve(mc.getSingleplayerServer().getWorldData().getLevelName() + ".jsonl")); }
		catch (java.io.IOException e) { throw new java.io.UncheckedIOException(e); }
	}

	void halt() { running = false; mc.execute(() -> bari.getPathingBehavior().cancelEverything()); }
	String status() { return doing + ", " + deaths + " deaths, reached " + reached; }

	// ------------------------------------------------------------ ladder

	private final List<Rung> ladder = List.of(
			new Rung("wood", () -> has(PLANK_WORTH, 0) && planksWorth() >= 60 || tier() >= 2, () -> gather("logs", () -> planksWorth() >= 60, logs())),
			new Rung("wooden pickaxe", () -> tier() >= 1, () -> tool(Items.WOODEN_PICKAXE, ItemTags.PLANKS)),
			new Rung("stone tools", () -> tier() >= 2 && has(is(Items.STONE_SWORD).or(is(Items.IRON_SWORD)).or(is(Items.DIAMOND_SWORD)), 1), () -> {
				gather("cobblestone", () -> count(COBBLE) >= 24, Blocks.STONE, Blocks.DEEPSLATE, Blocks.COBBLESTONE);
				if (tier() < 2) tool(Items.STONE_PICKAXE, ItemTags.STONE_TOOL_MATERIALS);
				sword(Items.STONE_SWORD, COBBLE);
			}),
			new Rung("food", () -> food() >= 6, this::hunt),
			new Rung("coal", () -> count(is(Items.COAL)) >= 8 || tier() >= 3, () -> gather("coal", () -> count(is(Items.COAL)) >= 8, Blocks.COAL_ORE, Blocks.DEEPSLATE_COAL_ORE)),
			new Rung("iron pickaxe", () -> tier() >= 3, () -> { iron(3); tool(Items.IRON_PICKAXE, ItemTags.IRON_TOOL_MATERIALS); }),
			new Rung("shield", () -> wearing(Items.SHIELD), () -> { iron(1); craft(Items.SHIELD, 3, PLANKS, IRON, PLANKS, PLANKS, PLANKS, PLANKS, null, PLANKS, null); equipShield(); }),
			new Rung("iron sword", () -> has(is(Items.IRON_SWORD).or(is(Items.DIAMOND_SWORD)), 1), () -> { iron(2); sword(Items.IRON_SWORD, IRON); }),
			new Rung("iron chestplate", () -> wearing(Items.IRON_CHESTPLATE), () -> armor(Items.IRON_CHESTPLATE, 8, IRON, null, IRON, IRON, IRON, IRON, IRON, IRON, IRON)),
			new Rung("iron leggings", () -> wearing(Items.IRON_LEGGINGS), () -> armor(Items.IRON_LEGGINGS, 7, IRON, IRON, IRON, IRON, null, IRON, IRON, null, IRON)),
			new Rung("iron helmet", () -> wearing(Items.IRON_HELMET), () -> armor(Items.IRON_HELMET, 5, IRON, IRON, IRON, IRON, null, IRON, null, null, null)),
			new Rung("iron boots", () -> wearing(Items.IRON_BOOTS), () -> armor(Items.IRON_BOOTS, 4, IRON, null, IRON, IRON, null, IRON, null, null, null)),
			new Rung("bucket", () -> has(is(Items.BUCKET).or(is(Items.WATER_BUCKET)), 1), () -> { iron(3); craft(Items.BUCKET, 3, IRON, null, IRON, null, IRON, null, null, null, null); }),
			new Rung("diamonds", () -> tier() >= 4 || count(is(Items.DIAMOND)) >= 3, () -> gather("diamonds", () -> count(is(Items.DIAMOND)) >= 3, Blocks.DIAMOND_ORE, Blocks.DEEPSLATE_DIAMOND_ORE)),
			new Rung("diamond pickaxe", () -> tier() >= 4, () -> tool(Items.DIAMOND_PICKAXE, ItemTags.DIAMOND_TOOL_MATERIALS)));

	@Override
	public void run() {
		try {
			on(() -> {
				mc.options.pauseOnLostFocus = false;
				var s = BaritoneAPI.getSettings();
				s.allowInventory.value = true; s.avoidance.value = true; s.chatControl.value = false; s.mineScanDroppedItems.value = true;
				return null;
			});
			BlockPos spawn = on(() -> mc.player.blockPosition());
			journal.log("start", "pos", spawn.toShortString());
			journal.log("knowledge", "found", Knowledge.survey(mc.getSingleplayerServer(), spawn), "source", "world seed");
			for (var mob : List.of(EntityTypes.WITHER_SKELETON, EntityTypes.BLAZE, EntityTypes.ENDERMAN)) foresee(mob);
			String test = System.getProperty("autopilot.lootTest");
			if (test != null) { lootTest(test); running = false; return; }
			while (running) {
				try {
					recover();
					tidy();
					Rung next = null;
					for (Rung r : ladder) {
						if (on(r.done::getAsBoolean)) {
							if (reached.add(r.name)) journal.log("milestone", "name", r.name, "minutes", Math.round((System.currentTimeMillis() - began) / 6000.0) / 10.0, "deaths", deaths);
						} else { next = r; break; }
					}
					if (next == null) { doing = "finished the ladder"; journal.log("finished", "deaths", deaths, "minutes", (System.currentTimeMillis() - began) / 60000); return; }
					doing = next.name;
					next.act.run();
				} catch (Failed | java.util.concurrent.CompletionException e) {
					journal.log("failed", "doing", doing, "why", String.valueOf(e.getMessage()), "pos", on(() -> mc.player == null ? "?" : mc.player.blockPosition().toShortString()));
					on(() -> { bari.getPathingBehavior().cancelEverything(); if (mc.player != null) mc.player.closeContainer(); return null; });
					pause(40);
				}
			}
		} catch (Stopped e) {
			journal.log("stopped", "doing", doing);
		} catch (Throwable t) {
			journal.log("crashed", "doing", doing, "why", t.toString());
			org.slf4j.LoggerFactory.getLogger("autopilot").error("brain crashed", t);
		}
	}

	/** -PlootTest="wither_skeleton 0 3 3 -1": kill these for real and log the drops, instead of playing. */
	private void lootTest(String spec) {
		var server = mc.getSingleplayerServer();
		var id = mc.player.getUUID();
		for (String line : spec.split(";")) {
			String[] w = line.trim().split(" ");
			int[] looting = Arrays.stream(w).skip(1).mapToInt(Integer::parseInt).toArray();
			var mob = Map.of("wither_skeleton", EntityTypes.WITHER_SKELETON, "blaze", EntityTypes.BLAZE, "enderman", EntityTypes.ENDERMAN).get(w[0]);
			journal.log("real kills", "mob", w[0], "looting", Arrays.stream(looting).boxed().toList(),
					"kills", server.submit(() -> Oracle.realKills(server.getPlayerList().getPlayer(id), mob, looting)).join());
		}
	}

	private void foresee(EntityType<?> mob) {
		var server = mc.getSingleplayerServer();
		var id = mc.player.getUUID();
		for (int[] looting : new int[][]{{0}, {3}, {0, 3, 3, 0, 3}}) journal.log("oracle", "mob", EntityType.getKey(mob).getPath(), "looting", Arrays.stream(looting).boxed().toList(),
				"next kills", server.submit(() -> Oracle.kills(server.getPlayerList().getPlayer(id), mob, 200, looting)).join());
	}

	// ------------------------------------------------------------ plumbing

	/** Do something on the game thread and wait for the answer. */
	private <T> T on(Supplier<T> f) {
		if (mc.isSameThread()) return f.get();
		if (!running) throw new Stopped();
		return mc.submit(() -> {
			if (mc.player == null || Autopilot.refusal(mc) != null) { running = false; throw new Stopped(); }
			return f.get();
		}).join();
	}
	private void pause(int ticks) {
		try { Thread.sleep(ticks * 50L); } catch (InterruptedException e) { throw new Stopped(); }
		if (!running) throw new Stopped();
	}
	private boolean waitFor(int ticks, BooleanSupplier c) {
		for (int i = 0; i < ticks; i += 2) { if (on(c::getAsBoolean)) return true; pause(2); }
		return on(c::getAsBoolean);
	}
	private void checkAlive() { if (on(() -> mc.player.isDeadOrDying())) throw new Failed("died"); }

	private void recover() {
		if (on(() -> mc.player.isDeadOrDying())) {
			deaths++;
			deathPos = on(() -> mc.player.blockPosition()); deathAt = System.currentTimeMillis();
			String cause = on(() -> mc.player.getCombatTracker().getDeathMessage().getString());
			journal.log("death", "number", deaths, "doing", doing, "cause", cause, "pos", deathPos.toShortString());
			on(() -> { bari.getPathingBehavior().cancelEverything(); mc.player.respawn(); mc.gui.setScreen(null); return null; });
			if (!waitFor(200, () -> !mc.player.isDeadOrDying())) throw new Failed("could not respawn");
			pause(20);
		}
		if (deathPos != null) {
			BlockPos p = deathPos; deathPos = null;
			doing = "getting dropped items back";
			boolean ok = go(new GoalNear(p, 1), 240 - (int) ((System.currentTimeMillis() - deathAt) / 1000));
			pause(20);
			journal.log("death items", "reached spot", ok);
		}
	}

	// ------------------------------------------------------------ inventory facts (game thread)

	private static final Predicate<ItemStack> PLANKS = s -> s.is(ItemTags.PLANKS), LOGS = s -> s.is(ItemTags.LOGS), IRON = is(Items.IRON_INGOT),
			STICK = is(Items.STICK), COBBLE = s -> s.is(ItemTags.STONE_TOOL_MATERIALS), PLANK_WORTH = s -> true;
	private static Predicate<ItemStack> is(Item i) { return s -> s.is(i); }
	private int count(Predicate<ItemStack> p) {
		int n = 0; var inv = mc.player.getInventory();
		for (int i = 0; i < 36; i++) { ItemStack s = inv.getItem(i); if (!s.isEmpty() && p.test(s)) n += s.getCount(); }
		return n;
	}
	private boolean has(Predicate<ItemStack> p, int n) { return count(p) >= n; }
	private int planksWorth() { return count(PLANKS) + 4 * count(LOGS); }
	private int tier() {
		if (has(is(Items.DIAMOND_PICKAXE), 1)) return 4;
		if (has(is(Items.IRON_PICKAXE), 1)) return 3;
		if (has(is(Items.STONE_PICKAXE), 1)) return 2;
		return has(is(Items.WOODEN_PICKAXE), 1) ? 1 : 0;
	}
	private static boolean edible(ItemStack s) { return s.has(DataComponents.FOOD) && !s.is(Items.ROTTEN_FLESH) && !s.is(Items.SPIDER_EYE) && !s.is(Items.POISONOUS_POTATO) && !s.is(Items.PUFFERFISH); }
	private int food() { return count(Brain::edible); }
	private boolean wearing(Item it) {
		for (var slot : net.minecraft.world.entity.EquipmentSlot.values()) if (mc.player.getItemBySlot(slot).is(it)) return true;
		return false;
	}
	private static Block[] logs() {
		List<Block> l = new ArrayList<>();
		for (var h : BuiltInRegistries.BLOCK.getTagOrEmpty(BlockTags.OVERWORLD_NATURAL_LOGS)) l.add(h.value());
		return l.toArray(Block[]::new);
	}

	// ------------------------------------------------------------ skills

	/** Baritone's miner sees ores through walls, so this is the x-ray at work. */
	private void gather(String what, BooleanSupplier enough, Block... blocks) {
		long end = System.currentTimeMillis() + 8 * 60_000L; int idle = 0;
		while (!on(enough::getAsBoolean)) {
			checkAlive();
			if (System.currentTimeMillis() > end) throw new Failed("ran out of time getting " + what);
			if (on(() -> count(s -> true) > 0 && mc.player.getInventory().getFreeSlot() < 0)) { stopMoving(); tidy(); }
			if (on(() -> bari.getMineProcess().isActive())) idle = 0;
			else if (++idle > 3) { idle = 0; explore(what); }
			else on(() -> { bari.getMineProcess().mine(blocks); return null; });
			for (int i = 0; i < 4; i++) { defend(); pause(5); }
		}
		stopMoving();
	}
	/** Hits the nearest monster in reach. Mining and walking go on, so this only stops it from being beaten for free. */
	private void defend() {
		on(() -> {
			LivingEntity foe = null; double bd = 3 * 3;
			for (Entity e : mc.level.entitiesForRendering()) {
				if (!(e instanceof net.minecraft.world.entity.monster.Enemy) || !(e instanceof LivingEntity l) || !l.isAlive() || l instanceof net.minecraft.world.entity.NeutralMob) continue;
				double d = e.distanceToSqr(mc.player); if (d < bd && mc.player.hasLineOfSight(e)) { bd = d; foe = l; }
			}
			if (foe == null) return null;
			hold(s -> s.is(ItemTags.SWORDS));
			if (mc.player.getAttackStrengthScale(0) < 1) return null;
			look(foe.getBoundingBox().getCenter());
			mc.gameMode.attack(mc.player, foe);
			mc.player.swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, false);
			return null;
		});
	}
	private void stopMoving() { on(() -> { bari.getPathingBehavior().cancelEverything(); return null; }); pause(5); }

	/** Nothing in the loaded chunks: walk to fresh ones, turning a little each time. */
	private void explore(String what) {
		double a = wander++ * 0.9;
		BlockPos p = on(() -> mc.player.blockPosition());
		journal.log("explore", "for", what);
		go(new GoalXZ(p.getX() + (int) (Math.cos(a) * 120), p.getZ() + (int) (Math.sin(a) * 120)), 90);
	}
	private boolean go(Goal goal, int seconds) {
		long end = System.currentTimeMillis() + seconds * 1000L; int idle = 0;
		on(() -> { bari.getCustomGoalProcess().setGoalAndPath(goal); return null; });
		while (System.currentTimeMillis() < end) {
			defend(); pause(10); checkAlive();
			if (on(() -> goal.isInGoal(mc.player.blockPosition()))) { stopMoving(); return true; }
			if (on(() -> bari.getCustomGoalProcess().isActive())) idle = 0; else if (++idle > 6) return false;
		}
		stopMoving();
		return false;
	}

	private void hunt() {
		long end = System.currentTimeMillis() + 5 * 60_000L;
		while (!on(() -> food() >= 6)) {
			checkAlive();
			if (System.currentTimeMillis() > end) throw new Failed("ran out of time hunting");
			LivingEntity prey = on(() -> {
				LivingEntity best = null; double bd = 64 * 64;
				for (Entity e : mc.level.entitiesForRendering()) {
					String id = BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getPath();
					if (!Set.of("cow", "pig", "sheep", "chicken", "rabbit").contains(id) || !(e instanceof LivingEntity l) || !l.isAlive() || l.isBaby()) continue;
					double d = e.distanceToSqr(mc.player); if (d < bd) { bd = d; best = l; }
				}
				return best;
			});
			if (prey == null) { explore("animals"); continue; }
			for (int i = 0; i < 150 && on(prey::isAlive); i++) {
				checkAlive();
				boolean near = on(() -> prey.distanceTo(mc.player) < 2.8);
				if (near) on(() -> {
					hold(s -> s.is(ItemTags.SWORDS)); look(prey.getBoundingBox().getCenter());
					if (mc.player.getAttackStrengthScale(0) >= 1) { mc.gameMode.attack(mc.player, prey); mc.player.swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, false); }
					return null;
				});
				else if (i % 5 == 0) on(() -> { bari.getCustomGoalProcess().setGoalAndPath(new GoalNear(prey.blockPosition(), 1)); return null; });
				pause(4);
			}
			BlockPos drop = on(prey::blockPosition);
			go(new GoalNear(drop, 0), 10);
		}
		stopMoving();
	}

	/** Makes sure there are n ingots: mines raw iron, then smelts it. */
	private void iron(int n) {
		if (on(() -> count(IRON) >= n)) return;
		Predicate<ItemStack> raw = is(Items.RAW_IRON);
		gather("iron", () -> count(IRON) + count(raw) >= n, Blocks.IRON_ORE, Blocks.DEEPSLATE_IRON_ORE);
		smelt(raw, IRON, n);
	}
	private void smelt(Predicate<ItemStack> in, Predicate<ItemStack> out, int want) {
		if (!on(() -> has(is(Items.FURNACE), 1))) {
			gather("cobblestone", () -> count(COBBLE) >= 8, Blocks.STONE, Blocks.DEEPSLATE, Blocks.COBBLESTONE);
			craft(Items.FURNACE, 3, COBBLE, COBBLE, COBBLE, COBBLE, null, COBBLE, COBBLE, COBBLE, COBBLE);
		}
		if (!on(() -> has(is(Items.COAL).or(is(Items.CHARCOAL)), 2))) gather("coal", () -> count(is(Items.COAL)) >= 4, Blocks.COAL_ORE, Blocks.DEEPSLATE_COAL_ORE);
		BlockPos at = place(Items.FURNACE);
		open(at, FurnaceMenu.class);
		on(() -> { move(in); move(is(Items.COAL).or(is(Items.CHARCOAL))); return null; });
		boolean ok = waitFor(20 * 11 * 40, () -> {
			if (mc.player.isDeadOrDying() || !(mc.player.containerMenu instanceof FurnaceMenu m)) return true;
			return m.getSlot(0).getItem().isEmpty() || count(out) + m.getSlot(2).getItem().getCount() >= want && m.getSlot(2).getItem().getCount() > 0;
		});
		checkAlive();
		on(() -> { if (mc.player.containerMenu instanceof FurnaceMenu) for (int s : new int[] {2, 0, 1}) click(s, 0, ContainerInput.QUICK_MOVE); return null; });
		pause(5);
		on(() -> { mc.player.closeContainer(); return null; });
		take(at);
		if (!ok) throw new Failed("furnace never finished");
	}

	// ------------------------------------------------------------ crafting

	private void tool(Item pick, net.minecraft.tags.TagKey<Item> head) {
		sticks(2);
		Predicate<ItemStack> h = head == ItemTags.PLANKS ? PLANKS : s -> s.is(head);   // PLANKS itself, so craft() knows to saw logs first
		craft(pick, 3, h, h, h, null, STICK, null, null, STICK, null);
	}
	private void sword(Item sword, Predicate<ItemStack> h) { sticks(1); craft(sword, 3, null, h, null, null, h, null, null, STICK, null); }
	@SafeVarargs private void armor(Item it, int ingots, Predicate<ItemStack>... grid) {
		if (!on(() -> has(is(it), 1))) { iron(ingots); craft(it, 3, grid); }
		on(() -> { move(is(it)); return null; });
		if (!waitFor(20, () -> wearing(it))) throw new Failed("could not put on " + it);
	}
	private void equipShield() {
		on(() -> {
			int s = slotOf(is(Items.SHIELD));
			if (s >= 0) { click(s, 0, ContainerInput.PICKUP); click(InventoryMenu.SHIELD_SLOT, 0, ContainerInput.PICKUP); }
			return null;
		});
		if (!waitFor(20, () -> wearing(Items.SHIELD))) throw new Failed("could not hold the shield");
	}
	private void planks(int n) {
		while (on(() -> count(PLANKS) < n)) {
			if (on(() -> count(LOGS) == 0)) gather("logs", () -> planksWorth() >= n + 16, logs());
			craft(null, 2, LOGS, null, null, null);
		}
	}
	private void sticks(int n) { while (on(() -> count(STICK) < n)) { planks(2); craft(Items.STICK, 2, PLANKS, null, PLANKS, null); } }

	/** Fills the grid by hand, one item per square; a 3-wide recipe puts a crafting table down first and picks it up after. */
	@SafeVarargs private void craft(Item result, int width, Predicate<ItemStack>... grid) {
		BlockPos table = null;
		if (width == 3) {
			if (!on(() -> has(is(Items.CRAFTING_TABLE), 1))) { planks(4); craft(Items.CRAFTING_TABLE, 2, PLANKS, PLANKS, PLANKS, PLANKS); }
			// Ask the square itself: tool heads bring their own predicate, so comparing with PLANKS misses them.
			int need = on(() -> { int n = 0; for (var g : grid) if (g != null && g.test(new ItemStack(Items.OAK_PLANKS))) n++; return n; });
			planks(need);
			table = place(Items.CRAFTING_TABLE);
			open(table, CraftingMenu.class);
		} else on(() -> { if (mc.player.containerMenu != mc.player.inventoryMenu) mc.player.closeContainer(); return null; });
		String missing = on(() -> {
			for (int i = 0; i < grid.length; i++) {
				if (grid[i] == null) continue;
				int from = slotOf(grid[i]);
				if (from < 0) return "square " + (i + 1);
				click(from, 0, ContainerInput.PICKUP); click(1 + i, 1, ContainerInput.PICKUP); click(from, 0, ContainerInput.PICKUP);
			}
			return null;
		});
		boolean ok = missing == null && waitFor(30, () -> { ItemStack r = mc.player.containerMenu.getSlot(0).getItem(); return !r.isEmpty() && (result == null || r.is(result)); });
		on(() -> {
			if (ok) click(0, 0, ContainerInput.QUICK_MOVE);
			else for (int i = 0; i < grid.length; i++) click(1 + i, 0, ContainerInput.QUICK_MOVE);
			return null;
		});
		pause(4);
		if (table != null) { on(() -> { mc.player.closeContainer(); return null; }); take(table); }
		if (!ok) throw new Failed("crafting " + result + (missing != null ? ": missing item for " + missing : ": no result"));
		if (result != null) journal.log("crafted", "item", String.valueOf(result));
	}

	// ------------------------------------------------------------ hands (game thread unless noted)

	private void click(int slot, int button, ContainerInput how) { mc.gameMode.handleContainerInput(mc.player.containerMenu.containerId, slot, button, how, mc.player); }
	/** Menu slot of the first matching stack in your own inventory (never the grid, armor or off hand). */
	private int slotOf(Predicate<ItemStack> p) {
		for (Slot s : mc.player.containerMenu.slots)
			if (s.container == mc.player.getInventory() && s.getContainerSlot() < 36 && s.hasItem() && p.test(s.getItem())) return s.index;
		return -1;
	}
	private void move(Predicate<ItemStack> p) { int s = slotOf(p); if (s >= 0) click(s, 0, ContainerInput.QUICK_MOVE); }
	private boolean hold(Predicate<ItemStack> p) {
		var inv = mc.player.getInventory();
		for (int i = 0; i < 9; i++) if (!inv.getItem(i).isEmpty() && p.test(inv.getItem(i))) { inv.setSelectedSlot(i); return true; }
		if (mc.player.containerMenu != mc.player.inventoryMenu) return false;
		int s = slotOf(p);
		if (s < 0) return false;
		click(s, inv.getSelectedSlot(), ContainerInput.SWAP);
		return true;
	}
	private void look(Vec3 at) {
		Vec3 d = at.subtract(mc.player.getEyePosition());
		mc.player.setYRot((float) Math.toDegrees(Math.atan2(-d.x, d.z)));
		mc.player.setXRot((float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z))));
	}

	/** Puts a block down next to us, digging a niche if we're in a tight tunnel. */
	private BlockPos place(Item item) {
		stopMoving();
		waitFor(40, () -> mc.player.onGround());
		BlockPos spot = on(this::freeSpot);
		if (spot == null) {
			BlockPos niche = on(() -> {
				for (Direction d : Direction.Plane.HORIZONTAL) {
					BlockPos b = mc.player.blockPosition().relative(d);
					var st = mc.level.getBlockState(b);
					if (st.getFluidState().isEmpty() && st.getDestroySpeed(mc.level, b) >= 0 && mc.level.getBlockState(b.below()).isCollisionShapeFullBlock(mc.level, b.below())) return b;
				}
				return null;
			});
			if (niche == null) { explore("room to place a block"); throw new Failed("nowhere to place " + item); }
			dig(niche);
			spot = niche;
		}
		BlockPos at = spot;
		on(() -> {
			if (!hold(is(item))) throw new Failed("no " + item + " to place");
			Vec3 top = Vec3.atCenterOf(at.below()).add(0, 0.5, 0);
			look(top);
			mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, new BlockHitResult(top, Direction.UP, at.below(), false));
			return null;
		});
		if (!waitFor(20, () -> mc.level.getBlockState(at).is(Block.byItem(item)))) throw new Failed("could not place " + item);
		return at;
	}
	private BlockPos freeSpot() {
		BlockPos me = mc.player.blockPosition();
		for (int r = 1; r <= 2; r++) for (int dy = 0; dy >= -1; dy--) for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
			BlockPos b = me.offset(dx, dy, dz);
			if (dx == 0 && dz == 0 || !mc.level.getBlockState(b).canBeReplaced() || !mc.level.getFluidState(b).isEmpty()) continue;
			if (!mc.level.getBlockState(b.below()).isCollisionShapeFullBlock(mc.level, b.below())) continue;
			if (mc.player.getBoundingBox().intersects(new net.minecraft.world.phys.AABB(b))) continue;
			if (!mc.level.getBlockState(b.above()).getCollisionShape(mc.level, b.above()).isEmpty() && r > 1) continue;
			return b;
		}
		return null;
	}
	private void open(BlockPos at, Class<? extends AbstractContainerMenu> kind) {
		for (int i = 0; i < 3; i++) {
			on(() -> {
				Vec3 c = Vec3.atCenterOf(at); look(c);
				mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, new BlockHitResult(c, Direction.UP, at, false));
				return null;
			});
			if (waitFor(20, () -> kind.isInstance(mc.player.containerMenu))) { pause(3); return; }
		}
		throw new Failed("could not open " + kind.getSimpleName());
	}
	private void dig(BlockPos at) {
		on(() -> { hold(s -> s.is(ItemTags.PICKAXES)); return null; });
		for (int i = 0; i < 400 && !on(() -> mc.level.getBlockState(at).canBeReplaced()); i++) {
			on(() -> { look(Vec3.atCenterOf(at)); mc.gameMode.continueDestroyBlock(at, Direction.UP); mc.player.swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, false); return null; });
			pause(1);
		}
		on(() -> { mc.gameMode.stopDestroyBlock(); return null; });
	}
	/** Breaks a table or furnace we put down and walks over it so it comes along. */
	private void take(BlockPos at) { dig(at); pause(5); go(new GoalNear(at, 0), 6); pause(5); }

	private static final Set<Item> JUNK = Set.of(Items.DIRT, Items.GRAVEL, Items.GRANITE, Items.DIORITE, Items.ANDESITE, Items.TUFF, Items.ROTTEN_FLESH,
			Items.SAND, Items.CALCITE, Items.RAW_COPPER, Items.LAPIS_LAZULI, Items.REDSTONE, Items.WHEAT_SEEDS, Items.LEATHER, Items.FEATHER);
	private void tidy() {
		if (on(() -> { int free = 0; for (int i = 0; i < 36; i++) if (mc.player.getInventory().getItem(i).isEmpty()) free++; return free >= 6; })) return;
		on(() -> {
			if (mc.player.containerMenu != mc.player.inventoryMenu) mc.player.closeContainer();
			int cobble = 0;
			for (Slot s : mc.player.inventoryMenu.slots) {
				if (s.container != mc.player.getInventory() || s.getContainerSlot() >= 36 || !s.hasItem()) continue;
				ItemStack st = s.getItem();
				boolean extra = COBBLE.test(st) && (cobble += st.getCount()) > 128;
				if (extra || JUNK.contains(st.getItem())) click(s.index, 1, ContainerInput.THROW);
			}
			return null;
		});
	}
}
