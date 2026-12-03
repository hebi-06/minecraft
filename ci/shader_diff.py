#!/usr/bin/env python3
"""Compare our resource-pack core shader with the vanilla one, line by line, WITHOUT printing any content
(the CI log is public): our "// RPG" lines and "// RPG BEGIN" .. "// RPG END" blocks are dropped first, then both
files are normalised (trimmed, inner whitespace collapsed, blank lines and // comments ignored) and compared.
Prints SAME when the rest is identical, otherwise the differing line ranges (numbers only)."""
import difflib
import re
import sys


def lines(path, ours):
    out = []
    skip = False
    for n, raw in enumerate(open(path, encoding="utf-8", errors="replace").read().splitlines(), 1):
        if ours:
            if "// RPG BEGIN" in raw:
                skip = True
                continue
            if "// RPG END" in raw:
                skip = False
                continue
            if skip or "// RPG" in raw:
                continue
        t = re.sub(r"//.*$", "", raw).strip()
        t = re.sub(r"\s+", " ", t)
        if t:
            out.append((n, t))
    return out


a = lines(sys.argv[1], False)
b = lines(sys.argv[2], True)
sm = difflib.SequenceMatcher(a=[t for _, t in a], b=[t for _, t in b], autojunk=False)
ops = [op for op in sm.get_opcodes() if op[0] != "equal"]
if not ops:
    print("SAME (%d lines)" % len(a))
for tag, i1, i2, j1, j2 in ops:
    ra = "%d-%d" % (a[i1][0], a[i2 - 1][0]) if i2 > i1 else "(none, after %d)" % (a[i1 - 1][0] if i1 else 0)
    rb = "%d-%d" % (b[j1][0], b[j2 - 1][0]) if j2 > j1 else "(none, after %d)" % (b[j1 - 1][0] if j1 else 0)
    print("%s vanilla %s <> ours %s" % (tag, ra, rb))
