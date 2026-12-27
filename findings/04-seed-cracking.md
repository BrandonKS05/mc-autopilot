# Getting the seed, and what it buys you

With the seed you know every structure, biome and ore. You can also work out [mob drops and, on 26.1 and later, villager trades](01-random-sequences.md).

| What you can see | Tool | Notes |
|---|---|---|
| Structures, End pillars, dungeons | [SeedcrackerX](https://github.com/19MisterX98/SeedcrackerX) | Collects clues while you walk around. Its README asks for 40 bits of "liftable" structures plus 32 regular bits |
| Nether bedrock | [Nether_Bedrock_Cracker](https://github.com/19MisterX98/Nether_Bedrock_Cracker), [in-game version](https://github.com/xpple/NetherBedrockCracker) | 1.18 and later. Use both floor and roof. Layers 4 and 123 say the most because bedrock is rarest there |
| Enchanting table offers | [EnchantmentCracker](https://github.com/Earthcomputer/EnchantmentCracker), [clientcommands](https://github.com/Earthcomputer/clientcommands) | Cracks your own enchanting seed, not the world's |
| Any `java.util.Random` output | [LattiCG](https://github.com/mjtb49/LattiCG) | The general tool: turns observations into inequalities and solves them as a lattice problem |

Once you have it, [cubiomes](https://github.com/Cubitect/cubiomes) finds structures and biomes without running the game.

**Why it works:** vanilla seeds are 64 bits, and structure placement uses only the lower 48. Every structure you find rules out most of the seeds that are left.

## Two things that trip people up
- Old Paper builds generated Nether bedrock slightly wrong. The cracker has a separate mode for Paper before 1.19.2 build 213.
- If the structure seed is found but no world seed fits, the admin probably typed the seed in by hand.

## Protecting a server
- [SeedGuard](https://github.com/DrexHD/SeedGuard) (Fabric) gives features and structures random salts, so their positions no longer lead back to the seed.
- [AntiSeedCracker](https://github.com/Tiegao1337/AntiSeedCracker) (Paper) places ores and structures from a separate 1024-bit seed.
- Neither README mentions loot or trade streams, which come straight from the world seed. [SequenceGuard](https://github.com/HEBEI77/SequenceGuard) covers those. We haven't tested any of the three.
