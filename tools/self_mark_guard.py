"""2026-12-27 내 화면 표시 (SelfRig · item.fsh rpgSelfNear) 와 우연히 같은 칸을 우리 아이템 그림에서 없앰.

리소스 팩 셰이더는 RGB 아래 세 비트가 011 · 100 · 101 이고 알파가 254 (불투명) 이거나 아래 세 비트가 001 (반투명) 인 칸을
카메라 3.2칸 안에서 버림 (주인에게만 보내는 날개 · 왕관 · 뼈 몸 사본이 1인칭에서 숨게). 다른 그림에 그런 칸이 있으면 손에 든 아이템
(1인칭) 에서 그 칸이 빠져 보이므로, 그 칸의 파랑을 하나 내려 표시가 아니게 함 (눈으로는 같음).

게임 시험 RpgCosmeticTests.noAccidentalSelfMarks 가 실패하면 이 도구를 돌리고 바뀐 그림을 올림:
    python3 tools/self_mark_guard.py            # 고침
    python3 tools/self_mark_guard.py --check    # 세기만
"""
import os
import sys

import numpy as np
from PIL import Image

ROOTS = ["src/main/resources/assets/rpg/textures/item", "src/main/resources/assets/rpg/textures/block"]


def marked(a):
    A = a[..., 3].astype(int)
    R = a[..., 0].astype(int)
    G = a[..., 1].astype(int)
    B = a[..., 2].astype(int)
    alpha = (A == 254) | ((A > 0) & (A < 254) & ((A & 7) == 1))
    return alpha & ((R & 7) == 3) & ((G & 7) == 4) & ((B & 7) == 5)


def main():
    check = "--check" in sys.argv
    here = os.path.dirname(os.path.abspath(__file__))
    repo = os.path.dirname(here)
    total = 0
    files = 0
    for rel in ROOTS:
        root = os.path.join(repo, rel)
        for dp, _dn, fn in os.walk(root):
            if os.sep + "self" in dp:
                continue
            for f in fn:
                if not f.endswith(".png"):
                    continue
                p = os.path.join(dp, f)
                a = np.asarray(Image.open(p).convert("RGBA")).copy()
                m = marked(a)
                n = int(m.sum())
                if not n:
                    continue
                total += n
                files += 1
                print(f"{n:5d}  {os.path.relpath(p, repo)}")
                if not check:
                    b = a[..., 2]
                    b[m] = b[m] - 1  # ...101 -> ...100
                    Image.fromarray(a, "RGBA").save(p)
    print(f"{'found' if check else 'fixed'} {total} texels in {files} files")
    return 1 if check and total else 0


if __name__ == "__main__":
    sys.exit(main())
