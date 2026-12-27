# Dupes: what they have in common

This is a history, not a list of working dupes. Dates and finders come from the [2b2t wiki](https://2b2t.miraheze.org/wiki/Duplication_glitch), which says its own list is incomplete. The last column is our reading of the 26.4.1 code.

| Dupe | When | Found by (per the wiki) | The mistake behind it | 26.4.1 |
|---|---|---|---|---|
| Donkey and llama dupes | 2017–2020 | kinorana; DeadlyDarkDragon, Bramblery, Metrez; Steve3 and Mahan; others | The animal is saved or unloaded while its inventory is still open or being emptied | Not checked |
| 11/11 dupe | Nov 2016 | Chunkr (unsure) | Player and dropped items are saved at different moments | Not checked |
| Recipe book dupe | July 2017 | leaked by kinorana | Clicking recipes while picking an item up breaks stack limits | Fixed in 1.12.1 (wiki) |
| Trident dupe | Feb 2025 | Killet, Laztec, Ionar, Autism Inc. | The throw removes the item without checking that it was still there | Not settled from the code alone |
| CoreProtect dupe | Feb 2026 | wcrm, Moregasms, Noah Kirby | A plugin rollback restores a chest whose items were already taken | Depends on the plugin, not the game |
| Villager shearing | 1.21.6 on | not stated | A villager holding up a shearable item could be sheared for it | **Closed.** Villagers refuse shears |
| Small dripleaf | 1.17–26.1.2 | not stated | Bone meal on an orphaned top half still dropped an item | **Closed.** It now checks for the other half |

The last two come from the [AnarchyExploitFixes](https://github.com/sylveya-com/AnarchyExploitFixes) source.

## The five mistakes
1. **Two saves, one item.** The item is written in two places at different times. Most animal, portal and disconnect dupes.
2. **Remove without checking.** The code takes the item and never confirms it got one.
3. **Undo that forgets a side effect.** Something is rolled back, but what it dropped stays.
4. **A copy made for show.** An item displayed by a mob or block turns out to be real.
5. **Contents without the container.** Something is still open after what holds it is gone.

When a new version comes out, look at new features for these five. Mobs that hold items, blocks that store items, and anything that crosses dimensions are the best places to start.

## The sulfur cube bug is not a dupe
Mojang tracks it as MC-311681. A primed sulfur cube can lose its TNT and become a mob that nothing can kill. Etianl found it and [6b6t was hit in October 2026](https://www.6b6t.org/en/blog/sulfur-cube-exploit). In 26.4.1, priming still trusts a remembered explosion setting and never checks that the block is still inside, so it looks unfixed. Server owners should cap how many cubes an area can hold, which is what 6b6t did.

## Studying dupes safely
[GoldenDupes](https://github.com/Ivan8or/GoldenDupes) recreates five patched dupes as a plugin for your own server. [DupersUnited](https://github.com/DupersUnited/dupersunited-mod) is a debugging mod for finding this kind of bug in menus.
