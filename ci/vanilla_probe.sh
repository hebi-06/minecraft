#!/usr/bin/env bash
# 2026-11-07 1번 (모드 없이 접속) 시험: 배포 jar 로 진짜 Fabric 서버를 켜고 (모드 jar + Fabric API — Polymer 는 모드 jar 안),
# 모드 없는 클라이언트 (바닐라 + 사진만 찍는 작은 모드 src/probe — Fabric API 없음) 로 접속해 서버 장면 (VanillaProbe) 마다 사진.
# 통과: 서버 로그 "[vanilla-probe] done" · 클라이언트 로그 "[vanilla-client] done" · 끊김 없음.
# 결과: ci-out/vanilla-server.log · vanilla-client.txt · vanilla-client-latest.log · shots/vanilla_*.png
set -u
# 2026-11-12 여러 묶음 (vfilm 목록 · vcensus) 이 같은 실행에서 돌면 로그 이름이 겹치지 않게 묶음 이름을 붙임 (기본 묶음 van 은 그대로)
SUF=""
if [ -n "${VGROUP:-}" ] && [ "${VGROUP}" != "van" ]; then SUF="-${VGROUP}"; fi
MC=$(grep '^minecraft_version=' gradle.properties | cut -d= -f2)
LOADER=$(grep '^loader_version=' gradle.properties | cut -d= -f2)
FAPI=$(grep '^fabric_version=' gradle.properties | cut -d= -f2)
JAR=$(ls build/libs/*.jar | grep -v -- '-sources' | head -1)
WS=$(pwd)
mkdir -p ci-out/shots
echo "mod jar: $JAR  minecraft $MC  loader $LOADER  fabric-api $FAPI"
unzip -l "$JAR" | grep -E "META-INF/jars/" || echo "(jar 안 jar 없음)"

INSTALLER=$(curl -sf https://meta.fabricmc.net/v2/versions/installer | python3 -c 'import json,sys; print(json.load(sys.stdin)[0]["version"])')
dir=/tmp/vanilla-server
rm -rf "$dir" && mkdir -p "$dir/mods"
cp "$WS/$JAR" "$dir/mods/"
curl -sfL -o "$dir/mods/fabric-api-$FAPI.jar" "https://maven.fabricmc.net/net/fabricmc/fabric-api/fabric-api/$FAPI/fabric-api-$FAPI.jar" || { echo "[vanilla] fabric-api download failed"; exit 2; }
curl -sfL -o "$dir/server.jar" "https://meta.fabricmc.net/v2/versions/loader/$MC/$LOADER/$INSTALLER/server/jar" || { echo "[vanilla] server launcher download failed"; exit 2; }
echo "eula=true" > "$dir/eula.txt"
# 2026-12-19 섬 맵에서 찍을 영상 (vfilm=boss:surtr_wall — 5장 큰 문 요새 테라스): 그 묶음만 섬 맵 세계 (level-type mmorpg:field · 보는 거리 10)
LT='minecraft\:flat'; VD=6
case "${VFILM:-}" in *surtr_wall*|*void_knight_pass*|*hel_story*|*scene:ch5*|*scene:ch6*|*scene:ch7*|*scene:ch8*|*scene:ch9*|*scene:tower*|*scene:raid*|*harbor*|*questboard*) LT='mmorpg\:field'; VD=10 ;; esac
printf 'online-mode=false\nenforce-secure-profile=false\nlevel-type=%s\nspawn-protection=0\nmax-tick-time=-1\nsync-chunk-writes=false\nview-distance=%s\nsimulation-distance=6\nserver-port=25565\nwhite-list=false\nenforce-whitelist=false\nmotd=vanilla probe\n' "$LT" "$VD" > "$dir/server.properties"

cd "$dir" || exit 2
rm -f in exit.code
mkfifo in
# 2026-11-11 VFILM=true (묶음 키 vfilm): 장면 없이 3D 효과 엔진 시범 룬 영상만 (VanillaProbe.film — 클라이언트가 틱마다 사진 → films.py)
# 2026-11-12 VFILM=<룬 목록> (묶음 키 vfilm=str_common+int+… — 계열 또는 계열_등급) · census (묶음 키 vcensus — 모든 룬의 사진 둘 · 파티클 다리 셈)
# 2026-11-12 직업 스킬도: vfilm=job:dragoon+job:executioner_ult (job:<직업> = 다섯 칸 · job:<스킬 id> = 하나 — films/vanilla_job_<스킬 id>)
FILMS_FLAG=""
# 2027-01-02 클라이언트 힙 한도 (vfilm=xmx2g+… — 램을 적게 준 런처로도 접속 · 팩 적용이 되는지): 첫 마디를 떼어 gradle 에 넘김
case "${VFILM:-}" in xmx*+*) x=${VFILM%%+*}; export PROBE_XMX=${x#xmx}; VFILM=${VFILM#*+}; echo "[vanilla] client heap limit $PROBE_XMX" ;; esac
if [ -n "${VFILM:-}" ] && [ "${VFILM}" != "false" ]; then FILMS_FLAG="-Dmmorpg.probe.films=${VFILM}"; fi
(java -Xmx3G -Dmmorpg.probe=true $FILMS_FLAG -jar server.jar nogui < in > out.log 2>&1; echo $? > exit.code) &
exec 3>in
t=0; up=0
while [ $t -lt 480 ]; do
  if grep -q 'Done (' out.log 2>/dev/null; then up=1; break; fi
  [ -f exit.code ] && break
  sleep 1; t=$((t + 1))
done
cd "$WS" || exit 2
echo "[vanilla] server up=$up after ${t}s"
grep -n -E "\[vanilla\]|polymer|Polymer|AutoHost|auto-host" "$dir/out.log" | head -n 80

code=1
if [ $up -eq 1 ]; then
  # 26.3 전용 서버는 허용 목록이 켜진 채 시작함 (CI 42375154420 — "You are not white-listed") — 설정 파일에 더해 콘솔로도 끔
  echo "whitelist off" >&3
  # 리소스 팩을 다 만들 때까지 (AutoHost 가 접속을 기다리게 하지만 넉넉히)
  sleep 20
  mkdir -p run-probe
  printf 'onboardAccessibility:false\nskipMultiplayerWarning:true\njoinedFirstServer:true\ntutorialStep:none\npauseOnLostFocus:false\nrenderDistance:6\nsimulationDistance:6\nguiScale:2\nnarrator:0\nsoundCategory_master:0.0\n' > run-probe/options.txt
  set +e
  # 2026-11-15 클라이언트 메모리 재기 (글꼴 그림판은 접속 때 통째로 풀려 메모리에 올라감 — 예산 확인): 5초마다 클라이언트 java (서버 · gradle 빼고 가장 큰 것) 의 RSS
  ( while true; do
      best=0
      for pid in $(pgrep java); do
        cmd=$(tr '\0' ' ' < /proc/$pid/cmdline 2>/dev/null)
        case "$cmd" in *server.jar*|*GradleDaemon*|*gradle-launcher*|*GradleWorkerMain*|*GradleWrapperMain*) continue ;; esac
        rss=$(awk '/VmRSS/ {print $2}' /proc/$pid/status 2>/dev/null)
        [ -n "$rss" ] && [ "$rss" -gt "$best" ] && best=$rss
      done
      echo "$(date +%s) $best" >> ci-out/client-mem${SUF}.txt
      sleep 5
    done ) &
  MEMPID=$!
  # 2026-11-17 영상 묶음 (VFILM) 은 40분까지 — 보스 영상 (신전 짓기 + 420장, 한 편 약 3.6분) 여섯이 20분을 넘어 마지막 영상이 잘렸음 (CI 43982885199 g1 ~ g3).
  # 클라이언트 잡 (timeout-minutes 50) 안
  PTIME=1200
  if [ -n "${FILMS_FLAG:-}" ]; then PTIME=2400; fi
  timeout $PTIME xvfb-run -a -s "-screen 0 1920x1080x24" ./gradlew probeClient --stacktrace --console=plain > ci-out/vanilla-client${SUF}.txt 2>&1
  pcode=$?
  kill $MEMPID 2>/dev/null
  echo "[vanilla] probe client exit $pcode"
  if [ -f ci-out/client-mem${SUF}.txt ]; then
    echo "[vanilla] client RSS MB (5s steps): $(awk '{printf "%d ", $2/1024}' ci-out/client-mem${SUF}.txt)"
    echo "[vanilla] client RSS max MB: $(awk 'BEGIN{m=0} {if ($2>m) m=$2} END{printf "%d", m/1024}' ci-out/client-mem${SUF}.txt)"
  fi
  grep -h "\[vanilla-client\]" ci-out/vanilla-client${SUF}.txt | head -n 60
  grep -h "\[vanilla-probe\] check\|\[vanilla-probe\] skills" "$dir/out.log" | sed 's/^.*\[vanilla-probe\] /  /' | head -n 80
  if grep -q "\[vanilla-probe\] done" "$dir/out.log" && grep -q "\[vanilla-client\] done" ci-out/vanilla-client${SUF}.txt \
      && ! grep -q "\[vanilla-probe\] check fail" "$dir/out.log"; then code=0; fi
fi

echo "stop" >&3
for _ in $(seq 1 90); do [ -f "$dir/exit.code" ] && break; sleep 1; done
exec 3>&-
[ -f "$dir/exit.code" ] || { pkill -f "jar server.jar nogui" || true; sleep 2; }

# 만든 리소스 팩 살피기 (Polymer — polymer/resource_pack.zip): 크기 · 블록 상태 덮어쓰기 · 직업 아이콘 모델
pack="$dir/polymer/resource_pack.zip"
if [ -f "$pack" ]; then
  echo "----- [vanilla] pack $(stat -c %s "$pack") bytes, $(unzip -Z1 "$pack" | wc -l) files"
  unzip -Z1 "$pack" | grep -E "blockstates/|items/vjob/" | head -n 16
  echo "--- note_block.json (앞)"
  unzip -p "$pack" assets/minecraft/blockstates/note_block.json 2>/dev/null | head -c 600; echo
fi
cp "$dir/out.log" ci-out/vanilla-server${SUF}.log 2>/dev/null || true
cp run-probe/logs/latest.log ci-out/vanilla-client-latest${SUF}.log 2>/dev/null || true
for f in run-probe/screenshots/probe_*.png; do [ -f "$f" ] && cp "$f" "ci-out/shots/vanilla_$(basename "$f" .png | sed 's/^probe_//').png"; done
# 영상 (VFILM): 틱마다 찍은 사진 → mp4 (ci/films.py — ci-out/films/vanilla_<계열>_<등급>.mp4 · .json)
if [ -d run-probe/films ]; then
  sudo apt-get install -y -qq ffmpeg > /dev/null 2>&1 || true
  python3 ci/films.py run-probe/films ci-out/films "" | tee ci-out/films-vanilla${SUF}.txt || true
fi
ls -la ci-out/shots | grep vanilla || true
echo "----- [vanilla] server errors"
grep -n -E "Exception|Caused by|/ERROR\]|/FATAL\]|\[vanilla-probe\]" ci-out/vanilla-server${SUF}.log | head -n 80
echo "----- [vanilla] client errors"
grep -n -E "Exception|Caused by|/ERROR\]|/FATAL\]|disconnect|Disconnect" ci-out/vanilla-client-latest${SUF}.log 2>/dev/null | head -n 60
echo "[vanilla] result $code"
exit $code
