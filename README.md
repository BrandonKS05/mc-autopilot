# mc-autopilot

Research on what is still possible on anarchy servers like 2b2t, and a bot that tries to beat Minecraft on its own. Everything here is for Minecraft Java 26.4 unless a page says otherwise.

## The best result so far
**Wither skeleton drops are a fixed list, and you can choose where you land on it.** If you know the world seed, switching between a plain sword and a Looting III sword decides which roll counts for the skull. In a real single-player world this gave **34 skulls from 200 kills**. Looting III alone averages 11.

All 500 real kills we made dropped exactly what we predicted. We haven't tried it on a server. [How it works, and who had the idea first](findings/01-random-sequences.md)

## What's here

| Folder | What it is |
|---|---|
| [findings/](findings/README.md) | Nine write-ups: loot prediction, coordinate leaks, chunk trails, seed cracking, dupes, travel, our own mods, ideas nobody has tested, and the BleedingPipe mod bug |
| [experiments/](experiments/) | The loot predictor, the kills we recorded, the tests, and a scanner for unsafe mods. Needs only Python 3 |
| [kb/](kb/) | A search engine over 52 research and mod repos plus our findings |
| [src/](src/) | The bot |
| [baritone/](baritone/README.md) | Our patch that makes Baritone 1.20.0 work on 26.4 |

## Search what other people found
This downloads the 52 repos at fixed versions (about 1 GB) and indexes them:

```bash
python3 kb/kb.py fetch
```
```bash
python3 kb/kb.py index
```
```bash
python3 kb/kb.py search palette new chunks
```

Every hit links to the exact lines on GitHub. `kb.py context <question>` prints the same hits as one block of text with sources, ready to paste into an AI chat. It matches words, not meaning, so try different wording if nothing comes up.

None of those repos are copied here. They belong to their authors, and some have no license, so read each one's terms before you reuse code.

## The bot
It plays survival by itself in a single-player world, working through a fixed list of goals. Baritone does the walking and mining. It is allowed to use the seed and to see ores through walls. It refuses to run on servers, on LAN worlds, or in any world whose name doesn't start with "Autopilot".

**Best run so far:** iron pickaxe at 5.8 minutes, full iron armor at 18.1, a bucket at 19.5 and a diamond pickaxe at 20.7. That is the end of its list for now. It died once, to a zombie, because it didn't fight back while mining. It does now.

**Not built yet:** farms, villager trading, the Nether, and the dragon.

To run it, build Baritone from [baritone/](baritone/README.md), put the jar in `libs/baritone.jar` and `run/mods/`, and start it with Java 25:

```bash
./gradlew runClient -Pworld=Autopilot1 -Pseed=1
```

Our runs also had our private mod OreFinder installed. It puts on armor and hits nearby monsters while a sword is in hand, so results without it may differ.

## Rules for this repo
- Say who found it. If we only read about it, we say so.
- Say how sure we are: tested, read in the code, or reported by someone else.
- No working instructions for crashing or lagging servers.

Our code and text are under the [MIT license](LICENSE). The Baritone patch is LGPL-3.0, like Baritone. This project isn't affiliated with Mojang, Microsoft or 2b2t.
