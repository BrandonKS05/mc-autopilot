# Finding where someone is

On an anarchy server, distance is the only protection a base has, so anything that leaks a coordinate matters. "26.4.1" below means we read that version's game code. It does not mean we tested on a server.

| Leak | Found by | What it gives away | Status in 26.4.1 |
|---|---|---|---|
| [Nocom](https://github.com/nerdsinspace/nocom-explanation) (2018–2021) | 0x22, Babbaj and others at Nerds Inc | Whether any chunk on the map is loaded | Vanilla sends no reply for blocks out of reach. The bug was in Paper's 1.12.2 patch. |
| [Randar](https://github.com/spawnmason/randar-explanation) (2022) | n0pf0x; write-up by leijurv | The last chunk the server loaded | Root cause gone: structure checks now use their own random generator |
| [Bees](https://github.com/epicfacethe3rd/BeeBox) | written up by epicfacethe3rd | Where a traded hive's bees last visited a flower | **Still there.** `flower_pos` is not on the list of tags the hive drops, and the bee data is sent to clients |
| [Texture rotation](https://github.com/rfresh2/NoTextureRotations) | ChromeCrusher is credited with the known guide | Exact coordinates from a screenshot of grass, stone or flowers | **Still there.** The variant is picked from the block position alone, with no seed involved |
| [Ore patterns](https://github.com/Hexay/orereversal) | Hexay | Coordinates from ore visible in a wall, if the seed is known | Not checked. Its README covers 1.18 and later |

## Nocom: the server answered a question it shouldn't have
Clicking a block too far away made Paper send that block back, so a player could fix a desync. It only checked that the chunk was loaded by *anyone*. A reply meant someone was nearby, and silence meant nobody was. With a limit on packets per second, the team stopped scanning at random and tracked players with a particle filter instead: about a thousand simulated positions, narrowed down by each hit or miss.

**Lesson:** look for replies that depend on something the player shouldn't know. Whether the server answers at all can be the leak.

## Randar: one random generator doing two jobs
Up to 1.12.2, loading a chunk reset the world's shared random generator to a value based on its region. The next block anyone mined used that same generator to place the dropped item. Three decimal positions are enough to recover the generator's full 48-bit state, and stepping it backwards leads to the region that was loaded.

It also works on old recordings. ReplayMod files from 1.12.2 servers still contain the numbers.

**Lesson:** ask which random generators are shared, and which of their outputs a player can see. [Finding 01](01-random-sequences.md) is what that question turns up today.

## Protecting yourself
- Never trade away a hive with bees in it. Craft a new one.
- Install NoTextureRotations before you take any screenshot or video, or use a resource pack without rotated textures.
- Don't show natural ore or bedrock in a picture. If the seed is known, they work like a fingerprint.
- Server owners: [AnarchyExploitFixes](https://github.com/sylveya-com/AnarchyExploitFixes) strips the bee data and blocks out-of-reach clicks.
