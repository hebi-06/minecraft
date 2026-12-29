#!/usr/bin/env python3
"""손에 든 무기 미리보기 (2026-12-29) — 자바 아이템 모델 (JSON + 그림) 을 바닐라와 같은 셈으로 1인칭 화면 · 3인칭 사람 손에 놓아 그린다 (게임을 켜기 전 크기 · 자세 확인).

  1인칭: 손 자리 (0.56, -0.52, -0.72) · display.firstperson_righthand · 세로 시야 70 · 16:9
  3인칭: 사람 모델의 오른팔 (든 팔 18°) → X -90° · Y 180° · (1, 2, -10)/16 · display.thirdperson_righthand

  python3 tools/weapon_hold_preview.py out.png <디자인 …>         # assets/rpg/models/item/model/<디자인>.json
다른 도구에서: tile(model, 그림 (H×W×4), 제목) → PIL 그림
"""
import json
import math
import os
import sys

import numpy as np
from PIL import Image, ImageDraw

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import java_model_view as jmv  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(ROOT, "src", "main", "resources", "assets", "rpg")
FACES = ("north", "south", "west", "east", "up", "down")
NORMAL = {"west": (-1, 0, 0), "east": (1, 0, 0), "down": (0, -1, 0), "up": (0, 1, 0), "north": (0, 0, -1), "south": (0, 0, 1)}


def rx(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[1, 0, 0], [0, c, -s], [0, s, c]])


def ry(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]])


def rz(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]])


def face_quad(f, t, face):
    """면의 네 꼭짓점 (그림의 왼쪽 위 · 오른쪽 위 · 오른쪽 아래 · 왼쪽 아래)"""
    (x0, y0, z0), (x1, y1, z1) = f, t
    return {"north": [(x1, y1, z0), (x0, y1, z0), (x0, y0, z0), (x1, y0, z0)],
            "south": [(x0, y1, z1), (x1, y1, z1), (x1, y0, z1), (x0, y0, z1)],
            "west": [(x0, y1, z0), (x0, y1, z1), (x0, y0, z1), (x0, y0, z0)],
            "east": [(x1, y1, z1), (x1, y1, z0), (x1, y0, z0), (x1, y0, z1)],
            "up": [(x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1)],
            "down": [(x0, y0, z1), (x1, y0, z1), (x1, y0, z0), (x0, y0, z0)]}[face]


def quads(model, img):
    """모델 → [(꼭짓점 4 × 3 (0 ~ 16 칸), 법선, 그림 조각 (h × w × 4), 빛남)]. img = 그림 하나 또는 {"#0": 그림, "#1": 그림} (tools/weapon_cards.py)"""
    out = []
    for e in model["elements"]:
        f, t = np.array(e["from"], float), np.array(e["to"], float)
        r = e.get("rotation")
        R, o = np.eye(3), np.zeros(3)
        if r:
            R, o = jmv.axis_matrix(r["axis"], r["angle"]), np.array(r["origin"], float)
        for face, fd in e["faces"].items():
            P = np.array(face_quad(f, t, face), float)
            P = (P - o) @ R.T + o
            u0, v0, u1, v1 = fd["uv"]
            sheet = img[fd["texture"]] if isinstance(img, dict) else img
            H, W = sheet.shape[:2]
            a, b, c, d = int(round(u0 * W / 16)), int(round(v0 * H / 16)), int(round(u1 * W / 16)), int(round(v1 * H / 16))
            tex = sheet[min(b, d):max(b, d), min(a, c):max(a, c)]
            if c < a:
                tex = tex[:, ::-1]
            if d < b:
                tex = tex[::-1]
            if tex.size:
                out.append((P, R @ np.array(NORMAL[face], float), tex, e.get("light_emission", 0) / 15.0))
    return out


def xform(display):
    """display 한 칸 → (옮김 (블록), 회전, 크기)"""
    rot = [math.radians(v) for v in display.get("rotation", [0, 0, 0])]
    return np.array(display.get("translation", [0, 0, 0]), float) / 16.0, rx(rot[0]) @ ry(rot[1]) @ rz(rot[2]), np.array(display.get("scale", [1, 1, 1]), float)


def draw(qs, W, H, fov, bg, light=((0.2, 1.0, -0.7), (-0.2, 1.0, 0.7)), dark=1.0):
    """카메라 공간 (오른쪽 +x · 위 +y · 앞 -z) 의 사각형들을 깊이 차례로 (비치는 칸은 뒤에 섞음)"""
    col = np.zeros((H, W, 3)) + np.array(bg, float)
    dep = np.full((H, W), 1e9)
    k = (H / 2.0) / math.tan(math.radians(fov) / 2)
    L0, L1 = (np.array(v, float) / np.linalg.norm(v) for v in light)
    late = []

    def fill(P, n, tex, glow, blend):
        z = -P[:, 2]
        if (z < 0.05).any():
            return
        sx, sy = W / 2 + k * P[:, 0] / z, H / 2 - k * P[:, 1] / z
        x0, x1 = max(0, int(math.floor(sx.min()))), min(W, int(math.ceil(sx.max())) + 1)
        y0, y1 = max(0, int(math.floor(sy.min()))), min(H, int(math.ceil(sy.max())) + 1)
        if x0 >= x1 or y0 >= y1:
            return
        # 면 위의 점 = P0 + a·(P1-P0) + b·(P3-P0) — 화면 점마다 (a, b) 를 품 (원근)
        A, B, C = P[1] - P[0], P[3] - P[0], P[0]
        gx, gy = np.meshgrid(np.arange(x0, x1) + 0.5, np.arange(y0, y1) + 0.5)
        D = np.stack([(gx - W / 2) / k, -(gy - H / 2) / k, -np.ones_like(gx)], axis=-1)
        N = np.cross(A, B)
        den = D @ N
        den = np.where(np.abs(den) < 1e-9, 1e-9, den)
        tt = (C @ N) / den
        X = D * tt[..., None] - C
        aa, bb, ab = A @ A, B @ B, A @ B
        det = aa * bb - ab * ab
        if abs(det) < 1e-16:
            return
        xa, xb = X @ A, X @ B
        a, b = (xa * bb - xb * ab) / det, (xb * aa - xa * ab) / det
        ok = (a >= 0) & (a < 1) & (b >= 0) & (b < 1) & (tt > 0.05) & (tt < dep[y0:y1, x0:x1] - 1e-6)
        if not ok.any():
            return
        h, w = tex.shape[:2]
        c = tex[np.clip((b * h).astype(int), 0, h - 1), np.clip((a * w).astype(int), 0, w - 1)]
        lit = min(1.0, 0.4 + 0.6 * (max(0.0, n @ L0) + max(0.0, n @ L1))) * dark
        lit = lit * (1 - glow) + glow
        ok &= c[..., 3] > 10
        al = c[..., 3:4] / 255.0 if blend else np.ones(c.shape[:2] + (1,))
        sub = col[y0:y1, x0:x1]
        sub[ok] = (sub * (1 - al) + c[..., :3] * lit * al)[ok]
        if not blend:
            dep[y0:y1, x0:x1][ok] = tt[ok]

    for q in qs:
        if q[2].shape[2] == 4 and ((q[2][..., 3] < 250) & (q[2][..., 3] > 10)).any():  # 비치는 칸만 뒤에 섞음 (구멍 = 알파 0 은 그냥 버림)
            late.append(q)
        else:
            fill(*q, False)
    for q in sorted(late, key=lambda q: q[0][:, 2].mean()):
        fill(*q, True)
    return Image.fromarray(np.clip(np.rint(col), 0, 255).astype(np.uint8), "RGB")


def box(lo, hi, c, R=None, t=None):
    out = []
    for face in FACES:
        P = np.array(face_quad(lo, hi, face), float)
        n = np.array(NORMAL[face], float)
        if R is not None:
            P, n = P @ R.T, R @ n
        if t is not None:
            P = P + t
        out.append((P, n, np.array([[list(c) + [255]]], float), 0.0))
    return out


def first_person(qs, model, W=480, H=270, bg=(150, 190, 255), dark=1.0):
    t, R, s = xform(model["display"]["firstperson_righthand"])
    arm = np.array([0.56, -0.52, -0.72])
    out = [((P / 16.0 - 0.5) * s @ R.T + t + arm, R @ n, tex, g) for P, n, tex, g in qs]
    img = draw(out, W, H, 70, bg, dark=dark)
    d = ImageDraw.Draw(img)
    d.line([(W / 2 - 4, H / 2), (W / 2 + 4, H / 2)], fill=(255, 255, 255))
    d.line([(W / 2, H / 2 - 4), (W / 2, H / 2 + 4)], fill=(255, 255, 255))
    return img


def third_person(qs, model, yaw=205.0, W=300, H=300, bg=(150, 190, 255), dist=4.6, pitch=8.0, dark=1.0, look=1.0):
    """사람 (오른팔 18° 들고 섬). 사람 모델 공간 (x 왼쪽 · y 아래 · z 뒤, 픽셀) → 세계 (위 +y · 앞 -z)"""
    flip = np.diag([-1.0, -1.0, 1.0])
    base = np.array([0.0, 1.501, 0.0])
    skin, shirt, pants, hair = (222, 178, 140), (58, 150, 170), (62, 66, 150), (70, 48, 32)
    a = rx(-math.radians(18.0))
    piv = np.array([-5.0, 2.0, 0.0]) / 16
    ppl = []

    def part(lo, hi, c, Rm=np.eye(3), pv=np.zeros(3)):
        for P, n, tex, g in box(np.array(lo, float) / 16, np.array(hi, float) / 16, c, Rm, pv):
            ppl.append((P @ flip.T * 0.9375 + base * 0.9375, flip @ n, tex, g))

    part((-4, -8, -4), (4, 0, 4), skin)
    part((-4.2, -8.2, -4.2), (4.2, -5, 4.2), hair)
    part((-4, 0, -2), (4, 12, 2), shirt)
    part((-3, -2, -2), (1, 10, 2), skin, a, piv)
    part((-1, -2, -2), (3, 10, 2), skin, np.eye(3), np.array([5.0, 2.0, 0.0]) / 16)
    part((-2, 0, -2), (2, 12, 2), pants, np.eye(3), np.array([-1.9, 12.0, 0.0]) / 16)
    part((-2, 0, -2), (2, 12, 2), pants, np.eye(3), np.array([1.9, 12.0, 0.0]) / 16)
    t, R, s = xform(model["display"]["thirdperson_righthand"])
    M = a @ rx(-math.pi / 2) @ ry(math.pi)
    off = np.array([1 / 16, 2 / 16, -10 / 16])
    for P, n, tex, g in qs:
        q = ((P / 16.0 - 0.5) * s @ R.T + t + off) @ M.T + piv
        ppl.append((q @ flip.T * 0.9375 + base * 0.9375, flip @ (M @ R @ n), tex, g))
    yw, pt = math.radians(yaw), math.radians(pitch)
    C = rx(pt) @ ry(yw)
    out = []
    for P, n, tex, g in ppl:
        q = (P - np.array([0.0, look, 0.0])) @ C.T - np.array([0.0, 0.0, dist])
        out.append((q, C @ n, tex, g))
    return draw(out, W, H, 45, bg, dark=dark)


def tile(model, img, title=None):
    qs = quads(model, {k: np.asarray(v, float) for k, v in img.items()} if isinstance(img, dict) else np.asarray(img, float))
    fp = first_person(qs, model)
    views = [third_person(qs, model, yaw=y, W=w, dist=5.4) for y, w in ((262.0, 460), (200.0, 300))]
    w = fp.width + sum(v.width for v in views) + 6 * 4
    h = max(fp.height, views[0].height) + 8
    out = Image.new("RGB", (w, h), (20, 20, 26))
    x = 4
    for im in [fp] + views:
        out.paste(im, (x, 4))
        x += im.width + 6
    if title:
        ImageDraw.Draw(out).text((10, 8), title, fill=(20, 20, 30))
    return out


def load(design):
    model = json.load(open(os.path.join(ASSETS, "models", "item", "model", design + ".json"), encoding="utf-8"))
    img = np.asarray(Image.open(os.path.join(ASSETS, "textures", "item", "model", design + ".png")).convert("RGBA"))
    W, H = model.get("texture_size", [img.shape[1], img.shape[1]])
    return model, img[:H if H <= img.shape[0] else img.shape[1]]


def main():
    out, names = sys.argv[1], sys.argv[2:]
    tiles = [tile(*load(n), n) for n in names]
    sheet = Image.new("RGB", (max(t.width for t in tiles), sum(t.height for t in tiles)), (20, 20, 26))
    y = 0
    for t in tiles:
        sheet.paste(t, (0, y))
        y += t.height
    sheet.save(out)
    print(out, sheet.size)


if __name__ == "__main__":
    main()
