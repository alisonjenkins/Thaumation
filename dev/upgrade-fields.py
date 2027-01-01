#!/usr/bin/env python3
"""Sorts the fields of each block in a log, for upgrade.sh to compare.

Leaves out only what a newer version may add or work out anew:
- a field of the Engine that is new in 0.5, while it still says "nothing"
- the Engine's nature (0.5), while it agrees with the essentia it holds
- what an Engine without Fabrico is doing: until 0.5 it could only hum
"""
import re
import sys

NEW_AND_EMPTY = {"limit: 0", "input: {}", "output: {}"}


def fields(inside):
    found, depth, start = [], 0, 0
    for at, char in enumerate(inside):
        depth += (char in "{[") - (char in "}]")
        if char == "," and depth == 0:
            found.append(inside[start:at].strip())
            start = at + 1
    return found + [inside[start:].strip()]


for line in sys.stdin:
    head, brace, rest = line.rstrip("\n").partition("{")
    if "has the following block data" not in head:
        print(line, end="")
        continue
    kept = sorted(fields(rest.rpartition("}")[0]))
    if 'id: "thaumation:essentia_engine"' in kept:
        held = next((f for f in kept if f.startswith("held: ")), "")
        aspect = re.search(r'aspect: ("[^"]*")', held)
        kept = [f for f in kept if f not in NEW_AND_EMPTY]
        if aspect:
            kept = [f for f in kept if f != "nature: " + aspect[1]]
            if aspect[1] != '"thaumaturge:fabrico"':
                kept = [f for f in kept if not f.startswith("state: ")]
    print(head + "{" + ", ".join(kept) + "}")
