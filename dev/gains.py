#!/usr/bin/env python3
"""Tells whether the Engine's recipes let anyone make something from nothing.

Usage: gains.py recipes.jsonl [MOD ...]

The dev script command "recipes" writes recipes.jsonl. Recipes of the named mods
are left out: where a mod gives things from nothing by itself, that hides what
the Engine would add.
Needs scipy.

Asks a linear program which items can be made with nothing used up, by running
any recipes any number of times: once without the Engine's own recipes and once
with them. Whatever appears only with them is a gain that the Engine causes.
Fluids, flux, fuel and essentia count as free, so it errs on the side of
finding a gain. Recipes that do not say what they take are left out. Water
turning concrete powder to concrete is no recipe, so it is added by hand.
"""
import json
import sys

import numpy as np
from scipy.optimize import linprog
from scipy.sparse import coo_matrix, hstack, identity

ENOUGH = 0.5


def made_from_nothing(recipes):
    """Returns {item: how much of 1} that the recipes make while using nothing up."""
    rows, entries, columns = {}, [], []

    def row(key):
        return rows.setdefault(key, len(rows))

    def column(name, changes):
        entries.extend((row(key), len(columns), by) for key, by in changes)
        columns.append(name)

    seen = set()
    for recipe in recipes:
        changes = [(recipe["gives"], recipe["count"])]
        for any_of in recipe["takes"]:
            slot = tuple(sorted(any_of.items()))
            changes.append((slot, -1))
            if slot in seen:
                continue
            seen.add(slot)
            for item, left in slot:
                column(None, [(slot, 1), (item, -1)] + ([(left, 1)] if left else []))
        column(recipe["by"], changes)
    at, by, value = zip(*entries)
    net = coo_matrix((value, (at, by)), shape=(len(rows), len(columns)))
    wanted = np.array([0.0 if isinstance(key, tuple) else -1.0 for key in rows])
    found = linprog(
        np.concatenate([np.zeros(len(columns)), wanted]),
        A_ub=hstack([-net, identity(len(rows))]).tocsr(),
        b_ub=np.zeros(len(rows)),
        bounds=[(0, None)] * len(columns) + [(0, 1)] * len(rows),
        method="highs",
    )
    if found.status != 0:
        sys.exit(f"no answer: {found.message}")
    amounts = found.x[len(columns):]
    uses = {name: x for name, x in zip(columns, found.x) if name and x > 1e-6}
    return {k for k, i in rows.items() if isinstance(k, str) and amounts[i] > ENOUGH}, uses


def main():
    with open(sys.argv[1], encoding="utf-8") as lines:
        loaded = [json.loads(line) for line in lines]
    recipes = [r for r in loaded if r["takes"] and r["by"].split(":")[0] not in sys.argv[2:]]
    recipes += [dict(r, ours=False, by="water/" + r["gives"]) for r in recipes
                if r["ours"] and r["gives"].endswith("_concrete")]
    ours = [r["by"] for r in recipes if r["ours"]]
    without, _ = made_from_nothing([r for r in recipes if not r["ours"]])
    with_ours, uses = made_from_nothing(recipes)
    caused = sorted(with_ours - without)
    print(f"{len(loaded)} recipes, {len(ours)} of them the Engine's")
    print(f"left out, as they do not say what they take: {sum(not r['takes'] for r in loaded)}")
    print(f"made from nothing without the Engine: {len(without)}", *sorted(without)[:10])
    print(f"made from nothing only with the Engine: {len(caused)}", *caused[:20])
    print("the Engine's recipes used:", *[by for by in ours if by in uses][:20])
    sys.exit(1 if caused else 0)


main()
