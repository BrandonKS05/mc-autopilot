# Baritone for Minecraft 26.4

[Baritone](https://github.com/cabaletta/baritone) v1.20.0 targets 26.3. This patch makes it build and run on 26.4. It changes 9 files (41 lines added, 42 removed) and is meant to leave pathfinding alone. It is under Baritone's own license, LGPL-3.0, in [LICENSE](LICENSE).

From this folder:

```bash
git clone --branch v1.20.0 https://github.com/cabaletta/baritone source
```
```bash
git -C source apply ../baritone-v1.20.0-to-mc26.4.1.patch
```

Build it as described in Baritone's `SETUP.md`, then copy the unoptimized Fabric jar to `libs/baritone.jar` (to compile the bot) and `run/mods/` (to play).

Most of the patch follows renamed classes and changed signatures. Two parts go further: the beacon beam pipelines are no longer registered at startup, and the separate checks for flowing water and lava are gone.
