# Ideas nobody here has tested yet

Each one says what would prove it wrong. If you test one, open an issue with the version, the server software and what you saw.

| # | Idea | Why it might work | What would kill it |
|---|---|---|---|
| 1 | **Skull steering on a server** | It works in single-player ([finding 01](01-random-sequences.md)), and stock Paper keeps the same streams | The server resets its streams, or other players kill wither skeletons too often to keep your place |
| 2 | **An activity meter for the whole server.** Find your place in a mob's stream, wait, then find it again | Everyone shares the stream, so the distance moved shows how many of that mob were killed by anyone, anywhere | The server resets its streams, or keeps one set per world |
| 3 | **Steering other drops** | Blazes and endermen use 1 number plain and 2 with Looting, and we confirmed those counts, so the same trick should apply | The gain is small, because half of all plain kills already drop something |
| 4 | **Seed-hiding plugins may miss loot** | SeedGuard and AntiSeedCracker describe hiding structures and ores, not loot streams | They reset the streams without saying so |
| 5 | **How reliable is the new-chunk trick on 26.4?** | The code still behaves as described ([finding 03](03-old-and-new-chunks.md)) | Too many false results when flying at full speed |
| 6 | **Do traded bees still leak coordinates on 26.4?** | The flower position is still sent ([finding 02](02-coordinate-leaks.md)) | The position is blank after a trade between two clients |
| 7 | **Trident dupe on 26.4** | The throw still copies the item first and removes it afterwards | The two steps can no longer be separated |

## Why number 2 matters most
Nocom told people where players were. This would only tell you *what they are doing*: whether someone is running a wither skeleton farm right now, and how fast. It would need no special packets, only ordinary kills, so there would be nothing unusual for an anti-cheat to see.

## Where new exploits tend to come from
Three questions found nearly everything in this repo:

1. Which random generators are shared, and which of their outputs can a player see?
2. When does the server's answer, or its silence, depend on something the player shouldn't know?
3. Which items are stored in two places, and what happens if only one of them is saved?
