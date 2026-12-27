"""Checks the predictor against drops recorded from Minecraft 26.4: its loot engine, and real mobs killed in a world.  python3 test_random_sequences.py"""
import json, pathlib, random
import random_sequences as rs

HERE = pathlib.Path(__file__).parent


def recordings():
    return [json.loads(l) for l in (HERE / "recorded/loot_engine_26.4.jsonl").open()]


def test_matches_the_game():
    for x in recordings():
        assert rs.kills(x["seed"], x["mob"], len(x["kills"]), x["looting"]) == x["kills"], (x["mob"], x["looting"])


def test_matches_real_kills():
    streams = {}                                       # these kills followed each other in one world
    for x in map(json.loads, (HERE / "recorded/real_kills_26.4.jsonl").open()):
        r = streams.setdefault(x["mob"], rs.Stream(x["seed"], "minecraft:entities/" + x["mob"]))
        assert [rs.kill(r, x["mob"], l) for l in x["looting"]] == x["kills"], x["mob"]


def test_wrong_seed_does_not_match():
    for x in recordings():
        assert rs.kills(x["seed"] + 1, x["mob"], len(x["kills"]), x["looting"]) != x["kills"]


def test_locate_finds_the_place_in_the_stream():
    pick = random.Random(7)
    for looting in (0, 3):
        used = pick.randrange(20_000)
        future = rs.kills(99, "wither_skeleton", 40, looting, used)
        fits = rs.locate(99, "wither_skeleton", future[:12], looting, 20_000)
        assert [f[0] for f in fits] == [used]
        r = rs.Stream(99, "minecraft:entities/wither_skeleton")
        r.s = fits[0][1]
        assert [rs.kill(r, "wither_skeleton", looting) for _ in range(28)] == future[12:]


def test_steering_plan_really_gives_those_skulls():
    for seed in range(5):
        skulls, levels = rs.steer(seed, 300)
        drops = rs.kills(seed, "wither_skeleton", 300, levels)
        assert sum("skull" in d for d in drops) == skulls


if __name__ == "__main__":
    for name, f in list(globals().items()):
        if name.startswith("test_"):
            f()
            print("ok  ", name)
