# Ideas from our own mods

These come from OreFinder, a private client mod. Its source isn't in this repo yet. This page describes the ideas worth copying and where they fall short. Boxes around ores, kill aura, auto totem and the like are left out, because every client has them.

## Finishing a seed crack with biomes
Structures only reveal the lower 48 bits of a seed. The top 16 leave 65,536 candidates, and the biomes you have already walked through can tell them apart.

The mod remembers up to 40 surface biomes, at least 48 blocks apart. It tries every top half against them and drops a candidate when more than a tenth of the samples miss. That runs in the background while you play.

## Seeing ores that anti-xray hides
Anti-xray works by lying about blocks. If you know the seed, you don't need to ask the server.

1. Generate the same seed on your own computer.
2. Save the position of every diamond and ancient debris.
3. Draw those positions in the real world, and hide each one once the spot turns to air.

This only works where the server uses normal world generation and the same game version made the chunk. A command for comparing the prediction with real ores exists, but we have no recorded accuracy figure.

## Scoring bases, not chests
Chests are everywhere, so the mod adds up what people actually build with. A total of 6 marks a base.

| Block | Points |
|---|---|
| Beacon | 6 |
| Ender chest, enchanting table, respawn anchor, shulker box | 5 |
| Anvil, brewing stand | 3 |
| Bed | 2 |
| Crafting table, furnace, villager job block | 1 |

Anything within 96 blocks of a village is ignored. **Weakness:** each chunk is scored once, so later building is missed.

## Finding a stronghold with two eyes of ender
Throw once, walk sideways, throw again. The mod crosses the two lines and also gives the Nether coordinates. It refuses to answer if the lines are less than 3° apart, because then a tiny error moves the result by hundreds of blocks.

## Leaving a sealed base without a trace
`/escape` checks the whole route first. Every block must be plain stone or dirt, with solid blocks around it, so it can't open a cave or a room. Then it tunnels out, replaces each block behind it, and climbs by filling the shaft under its own feet.

## Fixing ghost blocks
When the bot keeps bumping into nothing, the server thinks a block is there. Right-clicking the ground under that spot makes the server send the real blocks again.

## Testing your own server
`/probe` checks whether a server you run accepts things it shouldn't: creative items in survival, false flying claims, long jumps, operator commands. Two of its tests need fixing before you trust them. The flight and movement tests read the client's own state, so they can report the wrong result.
