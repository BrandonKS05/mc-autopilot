# Loot is a fixed list, and you can choose where you land on it

**In short:** if you know the world seed, you know what the next wither skeletons will drop. You can also change which roll decides the skull by switching swords between kills. In a real world that gave **34 skulls from 200 wither skeletons**. Looting III alone averages 11.

**Tested:** Minecraft 26.4 single-player, with 500 real kills. **Not tested:** any server.

## How it works
Since 1.20, each loot table draws its random numbers from its own named stream. A stream's start depends only on the world seed and the table's name. It doesn't matter who gets the kill, where or when. Everyone on the server shares the stream, and each kill moves it forward.

So the drops are a fixed list. What you control is how many numbers each kill uses up:

| How a wither skeleton dies | Numbers used | The skull depends on | Chance |
|---|---|---|---|
| Plain sword | 3 | the 3rd | 2.5% |
| Looting III sword | 5 | the 5th | 5.5% |
| No player involved | 2 | no skull possible | 0% |

Before each kill you can work out both results and pick the sword that leads to more skulls later. `steer` finds the best order for a whole run.

## Results

| Over 40 random seeds, 500 kills each (our calculation) | Skulls per 100 kills |
|---|---|
| Plain sword | 2.7 |
| Looting III | 5.3 |
| Switching swords as planned | **18.7** (lowest seed 14.2, highest 21.0) |

At those rates, three skulls for a Wither take about 16 kills instead of about 57.

## How we checked it
- **Streams:** we recalculated every stream saved in two of our own worlds, 38 of 38. Three wrong seeds matched none of the 11 streams we tried them on.
- **Real kills:** we spawned 500 mobs in a new world, killed them one by one and compared what fell on the ground. All 500 matched: 300 wither skeletons, 100 blazes and 100 endermen, with mixed swords and 27 deaths without a player.
- **Loot engine:** 4,200 more simulated kills, on three other seeds, also all match.
- **A mistake we fixed:** the first version got 59 of 200 Looting III wither skeleton kills wrong. A coal count of -1 is treated as 0 before the Looting bonus is added. Everything on the two seeds we tried after that fix matched the first time.
- **Coverage:** all 1,473 loot tables and 68 villager trade sets in 26.4.1 name their own stream. Chests that carry their own loot seed don't use it.

## Using it without server access
You need the seed and your place in the stream. The drops you see give away the place: in simulation, 6 or 7 plain kills in a row, or 4 or 5 with Looting III, left one match among 100,000 places. By our estimate, a billion places would take about 12 plain kills.

On a server:
- Anyone else killing the same mob moves the stream, so the plan breaks and you have to find your place again.
- The 1.21.4 wither skeleton table has the same rolls in the same order. Paper's 1.21.4 and current patches keep the shared streams. We read that code but didn't run it.
- The 2b2t seed is public (it is printed in the [Randar write-up](https://github.com/spawnmason/randar-explanation)). We don't know whether 2b2t's own server software changes any of this.

## Try it
```bash
python3 experiments/random_sequences.py steer 20261227 200
```
```bash
python3 experiments/test_random_sequences.py
```

`kills` lists upcoming drops, and `verify` checks the maths against one of your own saves. To repeat the real kills, build the bot and run:

```bash
./gradlew runClient -Pworld=AutopilotLoot -Pseed=1 "-PlootTest=wither_skeleton 0 3 3 -1 0"
```

## Who did what
The basic idea is **not ours**. These projects had it first:
- [SeedMapper](https://github.com/xpple/SeedMapper) predicts trial vault loot and finds your place in the stream from the drops.
- [loot-radar](https://github.com/wlm3201/loot-radar) predicts vaults and elder guardians, Looting included.
- [TradePredictor261](https://github.com/HackerRouter/TradePredictor261), [Villager Trade Predictor](https://github.com/Jimgannnnnn/26.x-Minecraft-Villager-Trade-Predict-Tool) and [mc-villager-rng-manipulation](https://github.com/Zetaggwp/mc-villager-rng-manipulation) predict villager trades on 26.1 and later.
- [SequenceGuard](https://github.com/HEBEI77/SequenceGuard) is a server plugin that defends against this kind of prediction.

**What we added:** choosing the sword per kill to steer the skull roll, the planner for it, and the recorded kills. We didn't find that idea in the projects above or in a short web search, but someone may have done it before us.

## Protecting a server
SequenceGuard resets every stream with a secret value, once a minute by default. Its README says this uses the vanilla command `/random reset * <number> false true`, so a scheduled command should also work without the plugin. Keep the number secret and change it every time.
