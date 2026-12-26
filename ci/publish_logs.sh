#!/usr/bin/env bash
# CI 로그를 ci-logs 브랜치 (작업 브랜치는 ci-logs-<브랜치>) 에 올림 (실행마다 덮어씀): 단계별 결과 SUMMARY.txt + 각 단계 로그 (긴 것은 앞 · 뒤만)
# GitHub API 로 바로 읽을 수 있게 (contents/<파일>?ref=ci-logs)
set -u
OUT=/tmp/ci-logs
rm -rf "$OUT" && mkdir -p "$OUT"
{
  echo "run: ${GITHUB_RUN_ID:-?}  attempt: ${GITHUB_RUN_ATTEMPT:-?}"
  echo "commit: ${GITHUB_SHA:-?}"
  # 일마다 단계 결과 (build 일 · client 일의 묶음마다 — ci-out/outcome-*.txt)
  if ls ci-out/outcome-*.txt > /dev/null 2>&1; then
    cat ci-out/outcome-*.txt
  else
    echo "build: (no outcome — build job did not finish)"
  fi
  echo "client (all groups): ${OUT_CLIENT_ALL:-?}"
} > "$OUT/SUMMARY.txt"
for f in ci-out/*; do
  [ -d "$f" ] && continue
  [ -f "$f" ] || continue
  name=$(basename "$f")
  lines=$(wc -l < "$f")
  if [ "$lines" -gt 4000 ]; then
    { head -n 400 "$f"; echo "… ($lines lines, middle cut) …"; tail -n 3000 "$f"; } > "$OUT/$name"
  else
    cp "$f" "$OUT/$name"
  fi
done
# 화면 시험 사진 (shots/*.png)
if [ -d ci-out/shots ]; then
  mkdir -p "$OUT/shots"
  cp ci-out/shots/* "$OUT/shots/" 2>/dev/null || true
fi
# 0.48.2 스킬 영상 (only=film,… — ci/films.py 의 mp4 · manifest)
if [ -d ci-out/films ]; then
  mkdir -p "$OUT/films"
  cp ci-out/films/* "$OUT/films/" 2>/dev/null || true
fi
# 2026-12-26 큰 영상 (GitHub 한 파일 100 MB 한도 — CI 51921165857: 크라켄 영상 158 MB 로 ci-logs 가 통째로 안 올라감): 90 MB 넘으면 1280 폭 · crf 30 으로 다시 담고,
#   그래도 크면 그 영상만 빼고 올림
for f in "$OUT"/films/*.mp4; do
  [ -f "$f" ] || continue
  sz=$(stat -c %s "$f")
  [ "$sz" -le 94371840 ] && continue
  command -v ffmpeg > /dev/null || { sudo apt-get update -qq > /dev/null 2>&1; sudo apt-get install -y -qq ffmpeg > /dev/null 2>&1; } || true
  if command -v ffmpeg > /dev/null; then
    ffmpeg -v error -y -i "$f" -vf "scale=1280:-2" -c:v libx264 -preset veryfast -crf 30 -pix_fmt yuv420p -an "$f.small.mp4" && mv "$f.small.mp4" "$f"
  fi
  sz=$(stat -c %s "$f")
  if [ "$sz" -gt 99614720 ]; then
    echo "film too big after re-encode: $f ($sz bytes) — left out"
    rm -f "$f"
  else
    echo "film re-encoded: $f ($sz bytes)"
  fi
done
# 0.26.0 룬 지속 시간 재기 (RpgRuneTimingTests — 게임 시험 로그가 길어 가운데가 잘리므로 따로)
grep -h "\[rune-timing\]" ci-out/gametest.txt 2>/dev/null > "$OUT/rune-timing.txt" || true
grep -h "\[job-timing\]" ci-out/gametest.txt 2>/dev/null > "$OUT/job-timing.txt" || true
# 2026-12-25 밸런스 잼 (RpgBalanceProbe [balance] · RpgJobBalanceProbe [balance-job] — 게임 시험 로그 가운데가 잘리므로 따로)
grep -h -E "\[balance(-job|-end|-steal)?\]" ci-out/gametest.txt 2>/dev/null > "$OUT/balance.txt" || true  # 2026-12-26 [balance-steal] 직업 흡혈
# 게임 시험마다 남기는 확인 줄 ([xxx-test] OK …) — 가운데가 잘려도 어느 시험이 지나갔는지 보이게
grep -h -o -E "\[[a-z0-9-]+-test\] (OK|FAIL).*" ci-out/gametest.txt 2>/dev/null > "$OUT/gametest-checks.txt" || true
# 오류 줄만 모아서 (컴파일 오류 · 실패한 시험 · 예외)
grep -n -E "error:|warning: \[|FAILED|Exception|Caused by|GameTest|failed|Failed|FAIL" ci-out/*.txt ci-out/*.log 2>/dev/null | head -n 600 > "$OUT/ERRORS.txt" || true
# 브랜치: main · wip · mc-* 는 ci-logs, 다른 작업 브랜치는 ci-logs-<브랜치> (동시에 돈 실행이 서로 덮어쓰지 않게)
BR=ci-logs
case "${GITHUB_REF_NAME:-}" in
  main | wip | mc-* | "") ;;
  *) BR="ci-logs-${GITHUB_REF_NAME//\//-}" ;;
esac
# build 일이 먼저 올리는 로그 (main 에서 캐시가 지워져 publish 일에 build 로그가 없을 때도 남게)
BR="${CI_LOGS_BRANCH:-$BR}"
cd "$OUT"
git init -q -b "$BR"
git config user.name "ci"
git config user.email "ci@users.noreply.github.com"
git add -A
git commit -q -m "logs: run ${GITHUB_RUN_ID:-?} (${GITHUB_SHA:-?})"
git push -q -f "https://x-access-token:${GITHUB_TOKEN}@github.com/${GITHUB_REPOSITORY}.git" "$BR" && echo "logs pushed to $BR"
