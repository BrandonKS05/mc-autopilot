#!/usr/bin/env python3
"""Minecraft's named random sequences: compute them from the world seed, and check that against a real save.

  random_sequences.py verify <world folder> <seed> [limit]  does seed + name reproduce every state the game saved?
  random_sequences.py state  <seed> <sequence id> [steps]   the first raw 64-bit outputs of one sequence
  random_sequences.py steer  <seed> [kills] [draws already used]
                                                            which sword to use for each kill to get the most skulls
  random_sequences.py kills  <seed> wither_skeleton|blaze|enderman [kills] [looting] [draws already used]
                                                            drops of the next player kills

A sequence is Xoroshiro128++ started from  mix(expand(seed XOR salt) XOR MD5(id)).  Nothing else goes in: not the
player, the position or the time. No dependencies; reads the save, never writes to it.
"""
import gzip, hashlib, pathlib, struct, sys

M = (1 << 64) - 1
SILVER, GOLDEN = 0x6A09E667F3BCC909, 0x9E3779B97F4A7C15


def mix(z):
    z = (z ^ z >> 30) * 0xBF58476D1CE4E5B9 & M
    z = (z ^ z >> 27) * 0x94D049BB133111EB & M
    return z ^ z >> 31


def start(seed, name, salt=0, include_seed=True, include_id=True):
    lo = ((seed if include_seed else 0) ^ salt) & M ^ SILVER
    hi = lo + GOLDEN & M
    if include_id:
        a, b = struct.unpack(">QQ", hashlib.md5(name.encode()).digest())
        lo, hi = lo ^ a, hi ^ b
    return mix(lo), mix(hi)


def rotl(x, k):
    return (x << k | x >> 64 - k) & M


def step(lo, hi):
    out = rotl(lo + hi & M, 17) + lo & M
    hi ^= lo
    return out, rotl(lo, 49) ^ hi ^ hi << 21 & M, rotl(hi, 28)


class Stream:
    """The game's own ways of turning raw outputs into numbers."""

    def __init__(self, seed, name, used=0):
        self.s = start(seed, name)
        for _ in range(used):
            self.next()

    def next(self):
        out, *self.s = step(*self.s)
        return out

    def below(self, n):
        m = (self.next() & 0xFFFFFFFF) * n
        if m & 0xFFFFFFFF < n:
            while m & 0xFFFFFFFF < (1 << 32) % n:
                m = (self.next() & 0xFFFFFFFF) * n
        return m >> 32

    def fraction(self):
        return (self.next() >> 40) / (1 << 24)


def kill(r, mob, looting=0):
    """One kill. Every number is drawn in the order the loot table asks for it. Looting -1: no player involved."""
    by_player, looting = looting >= 0, max(looting, 0)
    def extra():
        return int(looting * r.fraction() + 0.5) if looting else 0
    if mob == "wither_skeleton":
        coal = max(0, r.below(3) - 1)          # -1 counts as an empty stack, which Looting then grows from 0
        coal += extra()
        bone = r.below(3)
        bone += extra()
        chance = 0.035 + 0.01 * (looting - 1) if looting else 0.025
        skull = int(by_player and r.fraction() < chance)          # without a player this roll never happens
        got = [(coal, "coal"), (bone, "bone"), (skull, "wither_skeleton_skull")]
    else:
        one = r.below(2)
        got = [(one + extra(), {"blaze": "blaze_rod", "enderman": "ender_pearl"}[mob])]
    return "+".join(f"{c} {i}" for c, i in got if c > 0)


def kills(seed, mob, n=200, looting=0, used=0):
    """looting is one level, or a list of levels used in turn."""
    r = Stream(seed, "minecraft:entities/" + mob, used)
    levels = looting if isinstance(looting, list) else [looting]
    return [kill(r, mob, levels[i % len(levels)]) for i in range(n)]


def steer(seed, n=200, used=0):
    """Most wither skulls possible in n player kills if you may pick a plain or a Looting III sword before each one.

    A plain kill takes 3 numbers and tests the 3rd; a Looting kill takes 5 and tests the 5th. So the choice decides
    which number the skull is judged on. Returns (skulls, the Looting level to use for each kill).
    """
    r = Stream(seed, "minecraft:entities/wither_skeleton", used)
    f = [r.fraction() for _ in range(5 * n + 5)]
    best, choice = [0] * (5 * n + 6), []
    for left in range(1, n + 1):
        now, pick = [0] * len(best), bytearray(len(best))
        for p in range(3 * (n - left), 5 * (n - left) + 1):
            plain, looted = (f[p + 2] < 0.025) + best[p + 3], (f[p + 4] < 0.055) + best[p + 5]
            now[p], pick[p] = max((plain, 0), (looted, 3))
        best = now
        choice.append(pick)
    p, levels = 0, []
    for pick in reversed(choice):
        levels.append(pick[p])
        p += 5 if pick[p] else 3
    return best[0], levels


def locate(seed, mob, seen, looting=0, limit=1_000_000):
    """Which points in the stream fit these consecutive kills? Returns the draws used after the last one, for each fit."""
    r, fits = Stream(seed, "minecraft:entities/" + mob), []
    for used in range(limit):
        t = Stream.__new__(Stream)
        t.s = r.s
        if all(kill(t, mob, looting) == want for want in seen):
            fits.append((used, t.s))
        r.next()
    return fits


def nbt(data):
    """Just enough of an NBT reader for save files."""
    at = 0

    def take(fmt):
        nonlocal at
        v = struct.unpack_from(">" + fmt, data, at)
        at += struct.calcsize(">" + fmt)
        return v[0] if len(v) == 1 else v

    def text():
        nonlocal at
        n = take("H")
        at += n
        return data[at - n:at].decode("utf-8", "replace")

    def value(t):
        nonlocal at
        if t in (1, 2, 3, 4, 5, 6):
            return take("bhiqfd"[t - 1])
        if t == 8:
            return text()
        if t in (7, 11, 12):
            n = take("i")
            return [take({7: "b", 11: "i", 12: "q"}[t]) for _ in range(n)]
        if t == 9:
            k, n = take("b"), take("i")
            return [value(k) for _ in range(n)]
        out = {}
        while (k := take("b")):
            name = text()
            out[name] = value(k)
        return out

    kind = take("b")
    text()
    return value(kind)


def verify(world, seed, limit=100_000):
    f = next(pathlib.Path(world).rglob("random_sequences.dat"))
    d = nbt(gzip.decompress(f.read_bytes()))
    d = d.get("data", d)
    rows = d.get("sequences", {})
    good = 0
    for name, s in sorted(rows.items()):
        want = tuple(x & M for x in (s["source"] if isinstance(s, dict) else s))
        lo, hi = start(seed, name, d.get("salt", 0), d.get("include_world_seed", 1), d.get("include_sequence_id", 1))
        n = 0
        while (lo, hi) != want and n < limit:
            _, lo, hi = step(lo, hi)
            n += 1
        ok = (lo, hi) == want
        good += ok
        print(f"{'match' if ok else 'NO MATCH':9} {name:45} {n if ok else '-':>8} draws used")
    print(f"{good} of {len(rows)} saved sequences reproduced from the seed alone")
    return bool(rows) and good == len(rows)


if __name__ == "__main__":
    a = sys.argv[1:]
    if len(a) in (3, 4) and a[0] == "verify":
        sys.exit(0 if verify(a[1], int(a[2]), *map(int, a[3:])) else 1)
    if len(a) >= 3 and a[0] == "state":
        lo, hi = start(int(a[1]), a[2])
        for _ in range(int(a[3]) if len(a) > 3 else 5):
            out, lo, hi = step(lo, hi)
            print(f"{out:016x}")
    elif len(a) >= 2 and a[0] == "steer":
        skulls, levels = steer(*map(int, a[1:]))
        print(skulls, "skulls in", len(levels), "kills. L = Looting III sword, . = plain sword")
        print("".join("L" if x else "." for x in levels))
    elif len(a) >= 3 and a[0] == "kills":
        for i, d in enumerate(kills(int(a[1]), a[2], *map(int, a[3:])), 1):
            print(i, d or "nothing")
    else:
        sys.exit(__doc__)
