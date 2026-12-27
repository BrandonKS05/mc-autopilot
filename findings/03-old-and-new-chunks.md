# Telling whether anyone has been here before

A base hunter wants one fact about every chunk: did someone load it before me? A line of old chunks is a trail.

## The palette trick
**Credit:** etianl ([Trouser-Streak](https://github.com/etianl/Trouser-Streak)) for the idea and first public version, crosby for an earlier observation about air coming first, and rfresh2 for the clearest explanation, in the comments of [XaeroPlus](https://github.com/rfresh2/XaeroPlus).

Each chunk section carries a palette, a list of the block types in it.

1. While a chunk is being generated, types are added in the order the generator places them. Types that get replaced later stay on the list.
2. The chunk goes to the player like that, before it is ever saved.
3. Saving rebuilds the list, in the order blocks appear, with unused types dropped.

So a tidy palette means the chunk was loaded from disk, and someone was here before. A messy one means you just created it. XaeroPlus wants three messy sections before it calls a chunk new, because a server tick can disturb one.

The biome palette is even cleaner. It starts out filled with plains, so a leftover "plains" entry in a chunk with no plains means it is new.

**In 26.4.1:** we read the save, load and send code, and all three steps still work this way. Saving walks the blocks and builds a fresh palette, and sending writes the palette from memory unchanged. We haven't measured how often it is wrong on this version.

## Older signs
- **Liquids:** water or lava that starts flowing after you arrive means a new chunk. Fluid that has already spread means an old one. Works on any version, but only near liquids.
- **Missing blocks or biomes:** an overworld chunk without anything added in 1.18, or a Nether chunk without 1.16 blocks, was made before that update. This is how players on 2b2t follow trails from the 1.12 years.

## Following a trail automatically
[jeff mod](https://github.com/miles352/meteor-stashhunting-addon) keeps a moving average of the last old chunks it saw and steers toward it, circling when it loses the trail. Its `TrailFollower` flies the overworld and paths the Nether through Baritone.

Stash finding itself is simple. Meteor's `StashFinder` marks any chunk with at least 4 storage blocks by default.

## Protecting yourself
You can't avoid making old chunks, but you can make the trail useless: cross other people's trails, overshoot, and make the last stretch through an area that is already old.
