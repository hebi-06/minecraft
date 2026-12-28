package mmorpg.fabric.rune;

/** 계열 17개의 룬 효과 등록 (RUNE_FN — 계열마다 한 파일, 0.12.6 사신 계열은 자바 전용) + 0.16.0 한정 초월 룬 셋 (RuneLimited — 한정 뽑기 전용) · 0.17.0 무간참역 (RuneEndless) · 0.18.0 대지 가르기 (RuneTerra) · 0.19.0 세계수의 가호 (RuneGrove — 버프) · 0.20.0 심연의 낙인 (RuneAbyss — 적 약화) · 0.24.0 만년빙하 (RuneGlacier — 얼음 필드) · 0.25.0 두 스탯 계열 여섯 (RuneTide … RuneGladiator — 공용은 PairKit) */
final class RuneFamilies {
    private RuneFamilies() {}

    static void registerAll() {
        RuneMob.init(); // 2026-11-12 룬 스킬의 3D 몹 (스킬이 틱마다 옮김)
        RuneStr.register();
        RuneDex.register();
        RuneVit.register();
        RuneInt.register();
        RuneAxe.register();
        RuneBow.register();
        RuneHoly.register();
        RuneStorm.register();
        RuneAssassin.register();
        RuneBlade.register();
        RuneSpellblade.register();
        RuneElement.register();
        RuneSpirit.register();
        RuneSpiritKing.register(); // 12단계: 정령사 초월 룬 정령왕 강림
        RuneGravity.register();
        RuneReaper.register(); // 0.12.6: 사신 (피의 초승달 — 0.27.0 부터 낫 조건 없음)
        RuneBody.register();
        RuneStrike.register();
        RuneEndless.register(); // 0.17.0: 한정 초월 룬 무간참역
        RuneTerra.register(); // 0.18.0: 한정 초월 룬 대지 가르기
        RuneGrove.register(); // 0.19.0: 한정 룬 세계수의 가호 (버프)
        RuneAbyss.register(); // 0.20.0: 한정 룬 심연의 낙인 (적 약화)
        RuneGlacier.register(); // 0.24.0: 한정 초월 룬 만년빙하 (얼음 필드 · 빙결)
        RuneHelheim.register(); // 2026-11-28: 한정 초월 룬 헬헤임의 문 (망자의 손 · 끌어감 · 영혼의 폭풍 — 2026-11-29)
        RuneOath.register(); // 2026-12-19: 한정 초월 룬 선왕의 기록 (6장 「맹세」 — 얼음 칼 결계 · 맥동 · 맹세의 파편)
        RuneTrick.register(); // 2026-12-27: 한정 초월 룬 속이는 자의 기록 (8장 「아버지」 · 주간 레이드 로키 — 거짓의 막 · 거울 가면의 손톱 · 깨지는 가면)
        RuneFreyr.register(); // 2026-12-28: 한정 초월 룬 프레이의 검 (스스로 싸우는 신의 검 — 몸을 따라 도는 연속 참격 · 내리꽂기 · 재사용 20초)
        // 0.25.0: 두 스탯 계열 여섯 (마력+체력 해류 · 체력+마력 골렘 · 민첩+힘 무투 · 민첩+체력 사냥꾼 · 힘+마력 화산 · 체력+민첩 투사)
        RuneTide.register();
        RuneGolem.register();
        RuneMonk.register();
        RuneHunter.register();
        RuneVolcano.register();
        RuneGladiator.register();
        RuneSet.register(); // 2026-11-17 룬 재개발: 새 동작 (램파트 · 블레이드 헤일 — 아이스 랜스는 RuneInt)
        RuneMelee.register(); // 2026-11-28 근접 딜 새 룬 다섯 (크로스 컷 · 브루탈 클리브 · 팬텀 스러스트 · 모탈 스트라이크 · 그랜드 크로스)
        RuneSupport.register(); // 2026-11-28 지원 새 룬 다섯 (라이프 볼트 · 워 드럼 · 새크리드 서클 · 발키리 송 · 에덴 블룸)
        RuneVolt.register(); // 2026-12-03 새 룬 19 의 1묶음 번개 다섯 (스파크 체인 · 라이트닝 스트라이크 · 스태틱 케이지 · 썬더 클리브 · 스톰 클라우드)
        RuneWater.register(); // 2026-12-03 새 룬 19 의 2묶음 물 넷
        RuneSky.register(); // 2026-12-03 새 룬 19 의 3묶음 쏘고 던지는 다섯
        RuneBrawn.register(); // 2026-12-03 새 룬 19 의 4묶음 힘 · 체력 셋 (어퍼 크래시 · 볼더 토스 · 체인 훅)
        RuneRain.register(); // 2026-12-03 새 룬 19 의 4묶음 지원 둘 (워터 베일 · 힐링 레인)
    }

    /** 등록한 룬 효과 수 (함수 이름 — 정령사는 다섯 등급이 하나) */
    static int count() {
        return RuneCast.count();
    }
}
