#!/usr/bin/env python3
"""화면 시험 (클라이언트 사진첩) 을 몇 묶음으로 나눠 동시에 돌릴지 — GitHub Actions 의 matrix (build.yml 의 client 일) 로.

인자: CI 수동 실행의 only 입력
  비움          → 모드 없는 클라이언트 접속 시험만 (van — 2026-12-28 사용자 "모드 클라이언트는 하지 말라고 하지 않았나": main 배포는 서버 게임 시험 +
                  모드 없는 클라이언트로 판정, 모드 클라이언트 사진첩 (아래 DEFAULT) 은 only 로 고를 때만)
  none          → 사진첩 없이 (client 일 건너뜀)
  a,b;c,d       → 세미콜론으로 묶음, 쉼표로 묶음 안의 사진첩 키 (prod 를 넣으면 그 묶음에서 배포 환경 클라이언트도,
                  vanilla 를 넣으면 모드 없는 클라이언트 접속 시험도 — ci/vanilla_probe.sh, 2026-11-07 1번)
출력: GITHUB_OUTPUT 줄 'groups=<JSON 목록>' — 항목 {name, only, prod, vanilla}
사진첩 키: client weapon particle skill rune gear form nav mob arena boss monster tree
          scorpions kraken worm jorm nidhogg skoll ymir surtr mount pvp stattree runebreak mob9 hero skillbar weapons12 cosmetic gacha limited market storage rpgui
          glacier pairs job jobup void voidknight hel armorgear artifact motion relic smith workshop fx3d field fieldb fieldc fieldr fieldd fieldi fieldo fieldg
          fieldf fieldk (2026-12-19 불 나라 섬 · 균열 곶) fieldt (마을 · 거점) fieldh (2026-12-25 사냥터 부락 25곳)
          nation (2026-12-04 나라 섬 몬스터 여섯 — 특성마다 영상도 films/ 에)
"""
import json
import sys

# 모드 클라이언트 사진첩 묶음 (2026-12-28 부터 기본에서 뺌 — 손으로 only 에 키를 줄 때만 씀) (이름, 사진첩 키, 배포 환경 클라이언트도) — 걸린 시간 (2026-10 CI): rune 8분 · arena 7분 · 보스 사진첩은 하나에 4~7분 (공개 저장소 러너: rune 묶음 18분 · hero 2분)
# 묶음을 더하면 build.yml 의 publish 일에도 그 이름의 로그 캐시를 되살리는 줄 (actions/cache/restore — ci-<run>-client-<이름>-) 을 더해야 ci-logs 에 올라감
DEFAULT = [
    ("ui", "client,weapon,particle,skill,gear,form,nav,mob", True),
    ("rune", "rune", False),
    # 2026-12-19 신전 사진첩은 따로 (신전 14 — 한 묶음으로는 45분 시간 한도를 넘김, main CI 50502587218)
    ("arena", "arena", False),
    ("world", "boss,monster,tree", False),
    ("sk", "scorpions,kraken,mob9", False),
    ("wj", "worm,jorm,voidknight,nation", False),
    ("ns", "nidhogg,skoll,pairs", False),
    ("ys", "ymir,surtr,void", False),
    ("six", "mount,pvp,stattree,runebreak,hel,motion,fx3d", False),
    ("hero", "hero,skillbar,gacha,limited,rpgui,glacier,job,smith", False),
    ("w12", "weapons12,cosmetic,market,storage,jobup,armorgear,artifact,relic,workshop", False),
]
# 모드 없는 클라이언트 접속 시험만 하는 묶음 (사진첩 없이 — 배포 서버 + 바닐라 클라이언트)
VANILLA = ("van", "none")


def groups(only):
    only = (only or "").strip()
    if not only:
        return [{"name": VANILLA[0], "only": VANILLA[1], "prod": False, "vanilla": True}]
    if only.lower() == "none":
        return []
    out = []
    for i, part in enumerate(p for p in only.split(";") if p.strip()):
        keys = [k.strip() for k in part.split(",") if k.strip()]
        prod = "prod" in keys
        # 2026-11-11 모드 없는 클라이언트 영상 (VanillaProbe.film): vfilm = 시범, 2026-11-12 vfilm=<룬+룬…> (계열 또는 계열_등급) · vcensus (모든 룬 사진 · 셈)
        # 직업 스킬은 vfilm=job:<직업>+job:<스킬 id> (VanillaProbe.jobList)
        vfilm = False
        for k in keys:
            if k == "vfilm":
                vfilm = "true"
            elif k.startswith("vfilm="):
                vfilm = k[len("vfilm="):].replace("+", ",")
            elif k == "vcensus":
                vfilm = "census"
        vanilla = "vanilla" in keys or bool(vfilm)
        # 2026-11-15 shaderprobe 는 build 작업의 셰이더 시험 단계만 켬 (모드 클라이언트 묶음을 만들지 않음)
        keys = [k for k in keys if k not in ("prod", "vanilla", "vfilm", "vcensus", "shaderprobe") and not k.startswith("vfilm=")]
        out.append({"name": "g%d" % (i + 1), "only": ",".join(keys) if keys else "none", "prod": prod, "vanilla": vanilla, "vfilm": vfilm})
    # 2026-11-17 build.yml 의 publish 일은 g1 ~ g10 의 로그 캐시만 되살림 (더 많으면 ci-logs 에 안 올라감 — 묶음을 합쳐서 돌릴 것)
    if len(out) > 10:
        raise SystemExit("only: 묶음 %d개 — publish 가 되살리는 g1 ~ g10 보다 많음" % len(out))
    return out


if __name__ == "__main__":
    print("groups=" + json.dumps(groups(sys.argv[1] if len(sys.argv) > 1 else ""), separators=(",", ":")))
