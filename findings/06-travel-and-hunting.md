# Getting far, and finding things on the way

| Tool | By | What it does |
|---|---|---|
| [nether-pathfinder](https://github.com/babbaj/nether-pathfinder) | babbaj | Finds elytra routes through the Nether. Baritone uses it for elytra flight |
| Pitch40, in [Meteor](https://github.com/MeteorDevelopment/meteor-client) | Meteor team | Flies an elytra without rockets by diving at about 38° and climbing at about 55°, over and over |
| [jeff mod](https://github.com/miles352/meteor-stashhunting-addon) | miles352 | Follows trails of old chunks and logs stashes. Its README says two of its speed tricks no longer work on 2b2t |
| [Trouser-Streak](https://github.com/etianl/Trouser-Streak) | etianl | New-chunk detection and many experiments. The place to watch for new ideas |
| [ZenithProxy](https://github.com/rfresh2/ZenithProxy) | rfresh2 | Keeps an account online without a game window, and lets you take over at any time |
| [XaeroPlus](https://github.com/rfresh2/XaeroPlus) | rfresh2 | Draws old and new chunks on a map you can zoom out across the whole world |

## Putting them together
Each piece exists, but we found no single tool that does the whole loop:

1. Fly rocket-free with Pitch40, so the trip costs only elytra durability.
2. Mark each chunk old or new as it loads ([finding 03](03-old-and-new-chunks.md)).
3. Steer along the old ones.
4. Score every chunk for signs of a base, not only for chests ([finding 07](07-our-mods.md)).
5. Log out and send a message when the score is high.

ZenithProxy could do all of this without a graphics card, so one computer could run several accounts.

## What anti-cheats check
[Grim](https://github.com/GrimAnticheat/Grim) works out every movement a normal client could have made and flags the rest. Flight that obeys the real physics, like Pitch40, has nothing to flag. Speed tricks that send impossible positions do, and they stop working whenever the server updates.
