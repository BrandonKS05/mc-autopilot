package dev.brandon.autopilot;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

/** Opens (or creates) the bot's world when started with -Dautopilot.world=Autopilot..., and adds /autopilot. */
public final class Autopilot implements ClientModInitializer {
	private static Brain brain;
	private boolean opened;
	private int settle;

	/** Single-player only, never a LAN-shared world, and only worlds named Autopilot... so a real save can't be touched. */
	static String refusal(Minecraft mc) {
		var server = mc.getSingleplayerServer();
		if (!mc.isLocalServer() || server == null) return "only runs in single-player";
		if (server.isPublished()) return "won't run while the world is open to LAN";
		if (!server.getWorldData().getLevelName().startsWith("Autopilot")) return "only runs in worlds whose name starts with Autopilot";
		return null;
	}

	@Override
	public void onInitializeClient() {
		String world = System.getProperty("autopilot.world");
		if (world != null && !world.matches("Autopilot[A-Za-z0-9_-]*")) throw new IllegalArgumentException("autopilot.world must start with Autopilot");
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			if (world == null) return;
			if (!opened && mc.gui.screen() instanceof TitleScreen && mc.gui.overlay() == null) { opened = true; open(mc, world); }
			if (opened && brain == null && mc.player != null && mc.level != null && mc.gui.screen() == null && ++settle > 60) start(mc);
		});
		ClientCommandRegistrationCallback.EVENT.register((d, ctx) -> d.register(ClientCommands.literal("autopilot")
				.then(ClientCommands.literal("start").executes(c -> { say(start(Minecraft.getInstance())); return 1; }))
				.then(ClientCommands.literal("stop").executes(c -> { if (brain != null) brain.halt(); brain = null; settle = Integer.MIN_VALUE; say("stopped"); return 1; }))
				.then(ClientCommands.literal("status").executes(c -> { say(brain == null ? "off" : brain.status()); return 1; }))));
	}

	private static String start(Minecraft mc) {
		String no = refusal(mc);
		if (no != null) return no;
		if (brain != null) brain.halt();
		brain = new Brain(mc);
		brain.start();
		return "started";
	}

	static void say(String s) {
		var p = Minecraft.getInstance().player;
		if (p != null) p.sendSystemMessage(Component.literal("[Autopilot] " + s));
	}

	private static void open(Minecraft mc, String name) {
		if (mc.getLevelSource().levelExists(name)) { mc.createWorldOpenFlows().openWorld(name, () -> mc.gui.setScreen(new TitleScreen())); return; }
		Long seed = Long.getLong("autopilot.seed");
		mc.createWorldOpenFlows().createFreshLevel(name,
				new LevelSettings(name, GameType.SURVIVAL, new LevelSettings.DifficultySettings(Difficulty.EASY, false, false), false, WorldDataConfiguration.DEFAULT),
				new WorldOptions(seed != null ? seed : WorldOptions.randomSeed(), true, false), WorldPresets::createNormalWorldDimensions, new TitleScreen());
	}
}
