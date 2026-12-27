# Findings

| | Finding | Whose | How sure |
|---|---|---|---|
| 01 | [Loot is a fixed list, and you can choose where you land on it](01-random-sequences.md) | Prediction: others. Sword switching: ours | Tested with 500 real kills on 26.4 single-player, never on a server |
| 02 | [Finding where someone is](02-coordinate-leaks.md) | Others | Their reports, plus our reading of the 26.4.1 code |
| 03 | [Telling whether anyone has been here before](03-old-and-new-chunks.md) | Others | Same |
| 04 | [Getting the seed, and what it buys you](04-seed-cracking.md) | Others | Their documentation |
| 05 | [Dupes: what they have in common](05-dupes.md) | Others; the grouping is ours | 2b2t wiki, plus our reading of the code for two of them |
| 06 | [Getting far, and finding things on the way](06-travel-and-hunting.md) | Others | Their documentation and code |
| 07 | [Ideas from our own mods](07-our-mods.md) | Ours | Read in our code; accuracy mostly not measured |
| 08 | [Ideas nobody here has tested yet](08-ideas-to-test.md) | Ours unless linked | Untested |
| 09 | [BleedingPipe: when a mod's packet can run code](09-bleedingpipe.md) | Others; the checks and scanner are ours | Their reports, plus a search of our mods and 51 repos |

**The words we use:** *tested* means we ran it and compared the result. *Read in the code* means the game code says so but we didn't run it. Everything else is somebody's report, with a link.
