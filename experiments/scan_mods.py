#!/usr/bin/env python3
"""Lists mods that contain Java's unsafe object loader, the cause of the 2023 BleedingPipe bug (findings/09).

  scan_mods.py <mods folder or jar> ...

Reads files only, including jars packed inside jars. A hit is a reason to look, not proof of a bug: the danger is a mod
that uses the loader on data from the network. No hits does not prove a mod is safe either.
"""
import io, pathlib, sys, zipfile

NAMES = ("java/io/ObjectInputStream", "java/beans/XMLDecoder", "com/thoughtworks/xstream/XStream", "com/esotericsoftware/kryo/Kryo")
# How a class file stores the name of a class it really uses. A method that only mentions the type is stored differently.
LOADERS = {b"\x01" + len(n).to_bytes(2, "big") + n.encode(): n.rsplit("/", 1)[-1] for n in NAMES}


def scan(data, name):
    """Yields (where, class or None, what) for each hit, then (where, None, number of classes read)."""
    classes = 0
    with zipfile.ZipFile(io.BytesIO(data)) as z:
        for f in z.infolist():
            if f.filename.endswith(".class"):
                classes += 1
                code = z.read(f)
                for mark, label in LOADERS.items():
                    if mark in code:
                        yield name, f.filename, label
            elif f.filename.endswith(".jar"):
                yield from scan(z.read(f), f"{name} > {f.filename.rsplit('/', 1)[-1]}")
    yield name, None, classes


def main(paths):
    jars = sorted({j for p in map(pathlib.Path, paths) for j in (p.rglob("*") if p.is_dir() else [p]) if j.suffix in (".jar", ".disabled")})
    classes = hits = 0
    for jar in jars:
        try:
            for where, cls, what in scan(jar.read_bytes(), jar.name):
                if cls is None:
                    classes += what
                else:
                    hits += 1
                    print(f"{where}: {cls} uses {what}")
        except zipfile.BadZipFile:
            print(f"{jar.name}: could not be read")
    print(f"{len(jars)} files, {classes} classes read, {hits} to look at")


if __name__ == "__main__":
    main(sys.argv[1:]) if len(sys.argv) > 1 else sys.exit(__doc__)
