# BleedingPipe: when a mod's packet can run code

**In short:** in 2023, about 40 mods were found that could be made to run an attacker's code, on servers and on players' computers. It was used in real attacks. We checked our own mods and found no sign of the same mistake.

There is no working attack here. This one takes over people's computers, not only their game.

## What went wrong
Some mods sent data as Java objects and rebuilt them on the other side with `ObjectInputStream.readObject()`.

That method lets the *sender* choose which classes to create. Some classes run code while they are being rebuilt, so an attacker can chain a few together until one does something useful to them. The mod never gets to check the data first, because the damage is done while it is still being read.

It worked in both directions. A player could attack a server, and a hacked server could attack everyone who joined.

## Who found it
- **2022:** an issue on BdLib's GitHub pointed at the problem in March.
- **July 2023:** a forum post on the 9th described a live attack that stole players' Discord logins. [MMPA](https://blog.mmpa.info/posts/bleeding-pipe/) published the name BleedingPipe on the 29th and reported that someone had scanned the whole internet for vulnerable servers.
- **The wider list:** [dogboy21 and a group of server and modpack developers](https://github.com/dogboy21/serializationisbad) had been investigating too. Their list has 40 mods and says it isn't complete.

## Are you affected?
Minecraft itself is not: none of the 7,537 source files in 26.4.1 use `ObjectInputStream`. A server that doesn't run any of these mods isn't exposed to this bug.

The first attacks hit 1.7.10 and 1.12.2 servers, but the list also has many mods for 1.16.5 to 1.20.1. Some examples from [the full list](https://github.com/dogboy21/serializationisbad/blob/master/docs/mods.md):

| Mod | Fixed in |
|---|---|
| EnderCore (needed by EnderIO) | 0.2.0.40 for 1.7.10, 0.5.77 for 1.12.2 |
| BdLib | 1.9.5.1 for 1.7.10, 1.14.4.1 for 1.12.2 |
| LogisticsPipes | 0.10.0.71 for 1.7.10. 1.12 was never affected |
| Immersive Aircraft | 0.5.2, on every Minecraft version it supports |
| Smart Moving | Never fixed. Remove it, or use a patcher |

**If you run a modpack from before August 2023:** update these mods, then add [SerializationIsBad](https://github.com/dogboy21/serializationisbad) on the server and on every client. It blocks unexpected classes in the mods it knows about.

## What we checked

| What | Result |
|---|---|
| Our mods: OreFinder, the bot, the Baritone and SeedcrackerX ports | No use of it |
| Our 12 installed 26.4 mods, including the jars packed inside them (8,663 classes) | No use of it |
| The 51 repos in our knowledge base at the time | Four hits, none reachable from the network |

The four hits: Wurst reads its own key files, Grim reads its own settings file with a different loader, Voyager has an unused helper for local files, and ZenithProxy has a copied queue class that nothing loads this way.

We searched Java, Kotlin, Python, JavaScript, TypeScript and Scala files for known risky loaders. That is not a full security review. It can't rule out other kinds of bugs.

## Check your own mods
```bash
python3 experiments/scan_mods.py path/to/mods
```

It only reads files. A hit means "look at this", not "this is vulnerable". What matters is whether the data can come from another player or a server.

## If you write mods
- Never use Java serialization for packets. Read each field yourself, or use Minecraft's own packet codecs.
- Check sizes and ranges as you read.
- If you can't avoid it, set an `ObjectInputFilter` that allows only the classes you expect.
