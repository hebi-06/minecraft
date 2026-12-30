#!/usr/bin/env python3
"""아이템 그림 모음 자리 줄이기 (2026-12-30) — 모델이 실제로 쓰는 칸만 모아 그림을 다시 짜고 모델의 uv 를 옮김. 보이는 모습은 그대로.

왜: 모드 없는 접속은 아이템 그림이 모두 한 판 (8192 × 4096 = 33.55 M 칸) 에 들어감. 넘치면 8192 × 8192 (그래픽 메모리 128 MB 더). 무기 컨셉 그림이 늘면서 89% 부터 넘쳤고,
몹 · 이펙트 그림은 절반 넘게 빈자리였음 (몹 7.8 M 칸 가운데 4.2 M, 이펙트 8.0 M 칸 가운데 3.4 M 만 씀).

  python3 tools/tex_compact.py                    # vmob · vfx · fx3d · theater 를 다시 짬 (이미 빈틈없는 그림은 건드리지 않음 — 여러 번 돌려도 같음)
  python3 tools/tex_compact.py vfx                # 그 묶음만
  python3 tools/tex_compact.py --against HEAD     # 고치지 않고, 지금 모델의 면마다 보이는 칸이 그 커밋과 같은지 견줌 (다르면 종료 코드 1)

돌릴 때: 이 묶음의 그림을 만드는 도구 (vfx_*.py · rune_props.py · wyrd_props.py · boss_barrier.py …) 를 다시 돌린 뒤 한 번. vanilla_models.py 는 끝에서 저절로 부름.
(그 도구들은 자기 그림과 모델을 함께 쓰므로 안 돌려도 모습은 맞고 자리만 더 차지함 — 넘치면 게임 시험 itemAtlasRoom 이 잡음)

방법: 같은 면을 나눠 쓰는 그림들 (색만 다른 변형) 은 한 묶음 — 같은 자리로 옮김. 면마다 uv 가 덮는 칸 네모를 모으고, 겹치는 네모는 합치고, 높이가 가지런한 판에 채워 넣음
(fit · tools/weapon_cards.py 의 _skyline). 칸 · 장 (움직이는 그림) 은 그대로 복사, uv 는 칸 단위로 옮기기만 함.
"""
import argparse
import io
import json
import math
import os
import subprocess
import sys
import tarfile
from collections import defaultdict

import numpy as np
from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import weapon_cards  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RPG = os.path.join("src", "main", "resources", "assets", "rpg")
GROUPS = ("vmob", "vfx", "fx3d", "theater")
SNAP = 0.06  # 칸 경계에서 이만큼 안이면 경계로 봄 (uv 를 셋째 자리까지만 적은 모델이 있음)
KEEP = 0.93  # 높이가 이미 가지런한 그림은 새 판이 옛 판의 이 비율보다 작을 때만 다시 짬
SMALL = 7000  # 쓰는 칸이 이보다 적으면 작은 그림
HEIGHTS = (16, 32, 64, 128, 256, 512, 1024)


# ------------------------------------------------------------ 읽기 (작업 폴더 또는 커밋)


class Disk:
    def __init__(self, root=ROOT):
        self.base = os.path.join(root, RPG)

    def names(self, sub):
        d0 = os.path.join(self.base, sub)
        return sorted(os.path.relpath(os.path.join(d, f), d0).replace(os.sep, "/") for d, _, fs in os.walk(d0) for f in fs)

    def read(self, rel):
        p = os.path.join(self.base, rel)
        return open(p, "rb").read() if os.path.exists(p) else None


class Commit:
    """git 커밋의 모델 · 그림 (견주기용)"""

    def __init__(self, rev):
        raw = subprocess.run(["git", "archive", rev, RPG + "/models", RPG + "/textures/item"], cwd=ROOT, capture_output=True, check=True).stdout
        self.files = {}
        with tarfile.open(fileobj=io.BytesIO(raw)) as t:
            for m in t.getmembers():
                if m.isfile():
                    self.files[os.path.relpath(m.name, RPG).replace(os.sep, "/")] = t.extractfile(m).read()

    def names(self, sub):
        return sorted(k[len(sub) + 1:] for k in self.files if k.startswith(sub + "/"))

    def read(self, rel):
        return self.files.get(rel)


def bare(name):
    return name.split(":", 1)[1] if ":" in name else name


class Pack:
    """모델 모두 + 그림 (필요할 때 읽음)"""

    def __init__(self, src):
        self.src = src
        self.models = {n[:-5]: json.loads(src.read("models/" + n)) for n in src.names("models") if n.endswith(".json")}
        self._img, self._bound = {}, {}

    def chain(self, name):
        while name:
            m = self.models.get(name, {})
            yield name, m
            p = m.get("parent")
            name = bare(p) if p and p.startswith("rpg:") else None

    def resolve(self, name):
        """→ (상자를 가진 모델 이름, 그림 이름표) — 부모의 상자에 제 그림만 갈아 끼운 모델까지"""
        texs, own = {}, None
        for n, m in self.chain(name):
            for k, v in m.get("textures", {}).items():
                texs.setdefault(k, v)
            if own is None and "elements" in m:
                own = n
        return own, texs

    @staticmethod
    def texture(texs, ref):
        """그림 이름 (우리 것만 — 바닐라 그림은 빈 글자)"""
        for _ in range(8):
            if not ref.startswith("#"):
                return bare(ref) if ref.startswith("rpg:") else ""
            ref = texs.get(ref[1:], "")
        return ""

    def image(self, tex):
        """→ (장 × 세로 × 가로 × 4, mcmeta 또는 None)"""
        if tex not in self._img:
            raw = self.src.read("textures/%s.png" % tex)
            if raw is None:
                return None
            a = np.asarray(Image.open(io.BytesIO(raw)).convert("RGBA"))
            meta = self.src.read("textures/%s.png.mcmeta" % tex)
            meta = json.loads(meta) if meta else None
            h, w = a.shape[:2]
            fw, fh = w, h
            if meta and "animation" in meta:
                an = meta["animation"]
                fw, fh = an.get("width"), an.get("height")
                if not fw and not fh:
                    fw = fh = min(w, h)
                fw, fh = fw or w, fh or h
            if fw != w or h % fh:
                raise SystemExit("그림 장이 세로로 놓이지 않음: %s" % tex)
            self._img[tex] = (a.reshape(h // fh, fh, fw, 4), meta)
        return self._img[tex]


def cells(uv, W, H):
    """uv (0..16) 가 덮는 칸 네모 [x0, y0, x1, y1) 과 칸 단위 uv (경계 가까이는 경계로)"""
    px = []
    for v, q in zip(uv, (W, H, W, H)):
        p = v * q / 16.0
        r = round(p)
        px.append(float(r) if abs(p - r) < SNAP else p)
    x0, x1 = sorted((px[0], px[2]))
    y0, y1 = sorted((px[1], px[3]))
    x0, y0 = max(0, math.floor(x0)), max(0, math.floor(y0))
    x1, y1 = min(W, max(x0 + 1, math.ceil(x1))), min(H, max(y0 + 1, math.ceil(y1)))
    return (min(x0, W - 1), min(y0, H - 1), x1, y1), px


# ------------------------------------------------------------ 짜기


def merge(rects):
    """겹치는 네모를 합침 (합친 네모가 둘의 합보다 크지 않을 때 · 품은 것) → [(네모)] , {옛 네모: 품은 네모}"""
    out = sorted(set(rects), key=lambda r: (-(r[2] - r[0]) * (r[3] - r[1]), r))
    area = lambda r: (r[2] - r[0]) * (r[3] - r[1])  # noqa: E731
    changed = True
    while changed:
        changed = False
        kept = []
        for r in out:
            for i, k in enumerate(kept):
                if r[0] < k[2] and k[0] < r[2] and r[1] < k[3] and k[1] < r[3]:
                    u = (min(r[0], k[0]), min(r[1], k[1]), max(r[2], k[2]), max(r[3], k[3]))
                    if area(u) <= area(r) + area(k):
                        changed |= u != k
                        kept[i] = u
                        break
            else:
                kept.append(r)
        out = sorted(set(kept), key=lambda r: (-area(r), r))
    home = {}
    for r in set(rects):
        home[r] = next(k for k in out if k[0] <= r[0] and k[1] <= r[1] and k[2] >= r[2] and k[3] >= r[3])
    return sorted(set(home.values())), home


def fit(rects):
    """네모들을 정한 높이의 판에 (붙여서 — 아이템 판은 밉맵이 없어 옆 칸이 번지지 않음) → (W, H, 자리)

    높이를 가지런히 (작은 그림 16 · 32 · 64, 큰 그림 128 · 256): 바닐라는 높은 그림부터 줄지어 채우므로 높이가 제각각이면 줄마다 빈자리가 남음 — 같은 넓이라도
    무기 컨셉 (열 자루) 이 여덟 개 더 들어가던 것이 스물넷까지 (2026-12-30 AtlasRoom 셈). 거의 같은 넓이면 낮은 쪽."""
    size = [(r[3] - r[1] - 1, r[2] - r[0] - 1) for r in rects]  # 뒤집어서 (세로, 가로) — _skyline 은 폭을 정하고 높이를 구함. 한 칸씩 띄우므로 한 칸 작게 주고 붙임
    order = sorted(range(len(size)), key=lambda i: (-size[i][1], -size[i][0], i))
    need = sum((h + 1) * (w + 1) for h, w in size)
    for heights in ((16, 32, 64) if need < SMALL else (), (128, 256), (512, 1024)):
        got = []
        for H in heights:
            if max(h for h, _ in size) + 1 > H:
                continue
            r = weapon_cards._skyline(size, order, H - 1, 4096)
            if r is not None:
                W = max(16, (r[0] + 1 + 15) // 16 * 16)
                got.append((W * H, H, W, r[1]))
        if got:
            least = min(g[0] for g in got)
            _, H, W, pos = min((g for g in got if g[0] <= least * 1.06), key=lambda g: (g[1], g[0]))
            return W, H, [(x, y) for y, x in pos]
    return None


def groups_of(pack, dirs):
    """같은 면을 나눠 쓰는 그림 묶음 → [(그림들, [(상자를 가진 모델, 그림 이름표 열쇠)])]"""
    bind = defaultdict(set)
    for name in pack.models:
        own, texs = pack.resolve(name)
        if own is None:
            continue
        for k in {f["texture"] for e in pack.models[own]["elements"] for f in e.get("faces", {}).values()}:
            t = pack.texture(texs, k)
            if t:
                bind[(own, k)].add(t)
    up = {}

    def find(x):
        up.setdefault(x, x)
        while up[x] != x:
            x = up[x]
        return x

    for ts in bind.values():
        ts = sorted(ts)
        for t in ts:
            up[find(t)] = find(ts[0])
    out = defaultdict(lambda: (set(), []))
    for slot, ts in sorted(bind.items()):
        g = out[find(next(iter(ts)))]
        g[0].update(ts)
        g[1].append(slot)
    ok = tuple("item/%s/" % d for d in dirs)
    return [(sorted(ts), slots) for ts, slots in out.values() if all(t.startswith(ok) for t in ts)]


def compact(dirs=GROUPS, quiet=False):
    """그 묶음의 그림을 다시 짬 → 바뀐 그림 수"""
    disk = Disk()
    pack = Pack(disk)
    before = after = n = 0
    dirty = set()
    for texs, slots in groups_of(pack, dirs):
        imgs = {t: pack.image(t) for t in texs}
        if any(v is None for v in imgs.values()):
            continue
        shapes = {v[0].shape[1:3] for v in imgs.values()}
        if len(shapes) != 1:
            print("크기가 다른 그림이 면을 나눠 씀 — 그대로 둠: %s" % texs)
            continue
        H, W = shapes.pop()
        faces = []
        for own, key in slots:
            for e in pack.models[own]["elements"]:
                for side, f in e.get("faces", {}).items():
                    if f["texture"] == key:
                        if "uv" not in f:
                            raise SystemExit("uv 없는 면: %s" % own)
                        faces.append((own, f) + cells(f["uv"], W, H))
        rects, home = merge([f[2] for f in faces])
        got = fit(rects)
        before += W * H * len(texs)
        if got is None or (got[0], got[1]) == (W, H) or got[0] * got[1] > (KEEP if H in HEIGHTS else 1.25) * W * H:
            after += W * H * len(texs)
            continue
        nw, nh, pos = got
        at = dict(zip(rects, pos))
        for own, f, r, px in faces:
            k = home[r]
            dx, dy = at[k][0] - k[0], at[k][1] - k[1]
            f["uv"] = [round((px[0] + dx) * 16.0 / nw, 6), round((px[1] + dy) * 16.0 / nh, 6), round((px[2] + dx) * 16.0 / nw, 6), round((px[3] + dy) * 16.0 / nh, 6)]
            dirty.add(own)
        for own, _ in slots:
            if "texture_size" in pack.models[own]:
                pack.models[own]["texture_size"] = [nw, nh]
        for t in texs:
            old, meta = imgs[t]
            new = np.zeros((old.shape[0], nh, nw, 4), np.uint8)
            for k, (x, y) in at.items():
                new[:, y:y + k[3] - k[1], x:x + k[2] - k[0]] = old[:, k[1]:k[3], k[0]:k[2]]
            p = os.path.join(disk.base, "textures", t + ".png")
            weapon_cards._image(new).save(p, optimize=True)
            if meta and "animation" in meta:
                meta["animation"].update({"width": nw, "height": nh})
                with open(p + ".mcmeta", "w", encoding="utf-8") as out:
                    json.dump(meta, out, ensure_ascii=False, indent=2)
                    out.write("\n")
            n += 1
        after += nw * nh * len(texs)
    for own in sorted(dirty):
        with open(os.path.join(disk.base, "models", own + ".json"), "w", encoding="utf-8") as out:
            json.dump(pack.models[own], out, ensure_ascii=False, separators=(",", ":"))
            out.write("\n")
    if not quiet:
        print("%s: 그림 %d 장 다시 짬 · 모델 %d · 판 %.2f → %.2f M 칸" % (" ".join(dirs), n, len(dirty), before / 1e6, after / 1e6))
    return n


def against(rev, dirs=GROUPS):
    """면마다 보이는 칸이 그 커밋과 같은지 — 모델 (자식까지) × 상자 × 면, 움직이는 그림은 장마다"""
    old, new = Pack(Commit(rev)), Pack(Disk())
    ok = tuple("item/%s/" % d for d in dirs)
    faces = bad = 0
    missing = sorted(set(old.models) - set(new.models))
    for name in sorted(set(old.models) & set(new.models)):
        (oa, ta), (ob, tb) = old.resolve(name), new.resolve(name)
        if oa is None or ob is None:
            continue
        ea, eb = old.models[oa]["elements"], new.models[ob]["elements"]
        if not any(old.texture(ta, f["texture"]).startswith(ok) for e in ea for f in e.get("faces", {}).values()):
            continue
        if len(ea) != len(eb):
            bad += 1
            print("상자 수가 다름", name)
            continue
        for x, y in zip(ea, eb):
            if {k: v for k, v in x.items() if k != "faces"} != {k: v for k, v in y.items() if k != "faces"} or set(x["faces"]) != set(y["faces"]):
                bad += 1
                print("상자가 다름", name)
                break
            for side, f in x["faces"].items():
                g = y["faces"][side]
                t, u = old.texture(ta, f["texture"]), new.texture(tb, g["texture"])
                if not t.startswith(ok):
                    continue
                p, q = old.image(t), new.image(u)
                if p is None and q is None:
                    continue
                p, q = p[0], q[0]
                r, _ = cells(f["uv"], p.shape[2], p.shape[1])
                move = [vb * m / 16.0 - va * n / 16.0 for va, vb, n, m in zip(f["uv"], g["uv"], (p.shape[2], p.shape[1]) * 2, (q.shape[2], q.shape[1]) * 2)]
                dx, dy = round(move[0]), round(move[1])
                same = all(abs(v - o) < SNAP + 0.01 for v, o in zip(move, (dx, dy, dx, dy)))  # 네 귀가 같은 칸 수만큼 옮겨짐
                if same:
                    a, b = p[:, r[1]:r[3], r[0]:r[2]], q[:, r[1] + dy:r[3] + dy, r[0] + dx:r[2] + dx]
                    same = a.shape == b.shape and np.array_equal(a[..., 3], b[..., 3]) and np.array_equal(a[a[..., 3] > 0], b[b[..., 3] > 0])
                same = same and {k: v for k, v in f.items() if k != "uv"} == {k: v for k, v in g.items() if k != "uv"}
                faces += 1
                if not same:
                    bad += 1
                    if bad <= 12:
                        print("다름 %s %s %s → %s" % (name, side, f, g))
    print("%s 와 견줌: 면 %d · 다른 것 %d%s" % (rev, faces, bad, " · 없어진 모델 %d" % len(missing) if missing else ""))
    return bad == 0


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("dirs", nargs="*", default=list(GROUPS))
    ap.add_argument("--against", metavar="커밋")
    a = ap.parse_args()
    if a.against:
        sys.exit(0 if against(a.against, a.dirs) else 1)
    compact(a.dirs)


if __name__ == "__main__":
    main()
