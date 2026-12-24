package mmorpg.fabric.quest;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import mmorpg.core.Jobs;
import mmorpg.fabric.quest.BookScene.Key;
import mmorpg.fabric.quest.BookScene.Spread;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * 2026-12-24 직업의 서 (사용자 "직업 선택은 해당 사진처럼 하고 싶음" · 카드 "좌·우클릭 넘김 · Shift 고름" · "Claude가 직업마다 그림"): 서장 「나의 직업」 의 고르는
 * 창 (예전 대화창 목록) 대신 서재의 큰 책 ({@link BookScene}). 첫 쪽 = 고르는 법, 그 뒤 직업마다 한 쪽 (왼쪽 직업 그림 · 오른쪽 이름 · 역할 · 스킬 다섯) ·
 * 책 위에 그 직업 무기를 든 내 모습이 직업 스킬 동작을 되풀이. Shift → 붉은 도장 · "한 번 고르면 바꿀 수 없어요" → Shift 한 번 더 = 고름 (쪽이 직업 색으로 빛남) ·
 * F = 덮기 (다음에 고름).
 */
public final class JobBook {
    private JobBook() {}

    static final String HINT = "좌클릭 앞 쪽 · 우클릭 다음 쪽 · Shift 고르기 · F 덮기";
    /** 시험: 마지막에 연 책의 직업 차례 */
    public static List<String> lastOrder = List.of();

    /** 책을 쓸 수 있는지 (진짜 접속 — 시험 서버 · 가짜 · 머리 없는 창이면 예전 대화창) */
    public static boolean usable(ServerPlayer sp) {
        return TheaterScenes.auto(sp);
    }

    /** 직업의 서를 폄: chosen = 고른 직업 (책이 닫힌 뒤), later = 덮음 · 끊김 (고르지 않음). 펼 수 없으면 false */
    public static boolean open(ServerPlayer sp, List<Jobs.Job> jobs, Consumer<Jobs.Job> chosen, Runnable later) {
        return openAt(sp, jobs, 0, chosen, later) != null;
    }

    /** 같은 것 — start 쪽에서 (시험 · 영상) */
    public static BookScene openAt(ServerPlayer sp, List<Jobs.Job> jobs, int start, Consumer<Jobs.Job> chosen, Runnable later) {
        List<Spread> spreads = new ArrayList<>();
        spreads.add(new Spread() {
            @Override
            public String left() {
                return "intro_l";
            }

            @Override
            public String right() {
                return "intro_r";
            }

            @Override
            public String title() {
                return "직업의 서";
            }

            @Override
            public String hint() {
                return "우클릭으로 다음 쪽 — 직업마다 한 쪽씩";
            }
        });
        List<String> order = new ArrayList<>();
        for (Jobs.Job j : jobs) {
            order.add(j.id());
            spreads.add(new Spread() {
                @Override
                public String left() {
                    return "job_" + j.id() + "_art";
                }

                @Override
                public String right() {
                    return "job_" + j.id() + "_info";
                }

                @Override
                public String title() {
                    return j.name();
                }

                @Override
                public void shown(BookScene b) {
                    b.spirit(spirit(b, j));
                }
            });
        }
        lastOrder = List.copyOf(order);
        BookScene.Keys keys = (b, k) -> {
            int i = b.index();
            if (k == Key.F) {
                b.close(0, later);
                return;
            }
            if (k != Key.PICK) return;
            if (i <= 0) {
                b.hint("직업 쪽에서 Shift 로 골라요 — 우클릭으로 넘겨요");
                return;
            }
            Jobs.Job j = jobs.get(i - 1);
            b.ask(Key.PICK, "한 번 고르면 바꿀 수 없어요 — Shift 한 번 더: " + j.name() + " · 클릭: 그만두기",
                    () -> b.close(glow(j), () -> chosen.accept(j)));
        };
        return BookScene.open(sp, "cover_job", spreads, start, HINT, keys, later);
    }

    /** 직업 색 (밝은 쪽 — 빛 · 테두리) */
    static int glow(Jobs.Job j) {
        double[][] c = j.color();
        if (c == null || c.length == 0) return 0xF5D98E;
        double[] a = c[0];
        double[] b = c.length > 1 ? c[1] : c[0];
        double[] pick = (b[0] + b[1] + b[2]) > (a[0] + a[1] + a[2]) ? b : a;
        if ("mage".equals(j.id()) || "archer".equals(j.id())) pick = a;
        return rgb(pick);
    }

    static int accent(Jobs.Job j) {
        double[][] c = j.color();
        if (c == null || c.length == 0) return 0xF5D98E;
        return rgb(c.length > 1 ? c[1] : c[0]);
    }

    static int rgb(double[] c) {
        return ((int) Math.round(c[0] * 255) << 16) | ((int) Math.round(c[1] * 255) << 8) | (int) Math.round(c[2] * 255);
    }

    /** 책 위의 혼: 직업 무기 · 직업 스킬 동작 넷 · 동작마다 직업 효과 */
    static BookScene.Spirit spirit(BookScene b, Jobs.Job j) {
        String wt = QuestTalk.jobWeapon(j);
        String weapon = wt == null ? null : "rpg:" + wt + "_gold_l10";
        List<String> motions = new ArrayList<>();
        for (String m : MOTIONS.getOrDefault(j.id(), List.of())) motions.add(m);
        int light = glow(j), deep = accent(j);
        return new BookScene.Spirit(weapon, light, motions, k -> fx(b, j.id(), k, light, deep));
    }

    static final java.util.Map<String, List<String>> MOTIONS = java.util.Map.of(
            "swordsman", List.of("jb_swordsman_flurry", "jb_swordsman_flash", "jb_swordsman_moon", "jb_swordsman_ult"),
            "warrior", List.of("jb_warrior_crush", "jb_warrior_whirl", "jb_warrior_spirit", "jb_warrior_ult_final"),
            "mage", List.of("jb_mage_bolts", "jb_mage_orb", "jb_mage_overload", "jb_mage_ult"),
            "archer", List.of("jb_archer_volley", "jb_archer_cross", "jb_archer_burst", "jb_archer_ult"),
            "assassin", List.of("jb_assassin_bloom", "jb_assassin_daggers", "jb_assassin_veil", "jb_assassin_ult_final"),
            "priest", List.of("jb_priest_heal", "jb_priest_stigma", "jb_priest_step", "jb_priest_ult"),
            "guardian", List.of("jb_guardian_bash", "jb_guardian_rush", "jb_guardian_bulwark", "jb_guardian_ult"));

    /** 동작 k 의 효과 (혼 둘레 — 무대 기준) */
    static void fx(BookScene b, String job, int k, int light, int deep) {
        Theater.Stage st = b.stage;
        Vec3 c = b.spiritAt(0.55);
        ParticleOptions dl = new DustParticleOptions(light, 1.0F), dd = new DustParticleOptions(deep, 1.2F);
        st.fx(dl, c.x, c.y, c.z, 14, 0.35, 0.35, 0.25, 0);
        st.fx(dd, c.x, c.y, c.z, 10, 0.45, 0.3, 0.3, 0);
        boolean ult = k == 3;
        switch (job) {
            case "swordsman" -> {
                st.fx(ParticleTypes.SWEEP_ATTACK, c.x, c.y + 0.1, c.z + 0.25, ult ? 5 : 2, 0.35, 0.15, 0.1, 0);
                st.fx(ParticleTypes.END_ROD, c.x, c.y, c.z, ult ? 30 : 10, 0.4, 0.4, 0.3, 0.06);
                st.sound("entity.player.attack.sweep", c.x, c.y, c.z, 0.7, 1.2);
            }
            case "warrior" -> {
                st.fx(ParticleTypes.FLAME, c.x, c.y - 0.2, c.z, ult ? 40 : 16, 0.45, 0.25, 0.3, 0.05);
                st.fx(ParticleTypes.LAVA, c.x, c.y - 0.3, c.z, ult ? 8 : 3, 0.3, 0.1, 0.2, 0);
                st.sound(ult ? "entity.generic.explode" : "entity.player.attack.strong", c.x, c.y, c.z, ult ? 0.5 : 0.7, 0.9);
            }
            case "mage" -> {
                st.fx(ParticleTypes.ENCHANTED_HIT, c.x, c.y + 0.3, c.z, ult ? 40 : 16, 0.4, 0.4, 0.3, 0.2);
                st.fx(ParticleTypes.END_ROD, c.x, c.y + 0.5, c.z, ult ? 24 : 8, 0.3, 0.3, 0.3, 0.08);
                st.sound("entity.illusioner.cast_spell", c.x, c.y, c.z, 0.6, 1.3);
            }
            case "archer" -> {
                st.fx(ParticleTypes.CRIT, c.x, c.y + 0.2, c.z + 0.3, ult ? 40 : 16, 0.25, 0.3, 0.4, 0.4);
                st.fx(ParticleTypes.ELECTRIC_SPARK, c.x, c.y + 0.3, c.z, ult ? 20 : 8, 0.3, 0.3, 0.3, 0.1);
                st.sound("entity.arrow.shoot", c.x, c.y, c.z, 0.8, 1.2);
            }
            case "assassin" -> {
                st.fx(ParticleTypes.WITCH, c.x, c.y, c.z, ult ? 40 : 16, 0.4, 0.35, 0.3, 0.02);
                st.fx(ParticleTypes.SMOKE, c.x, c.y - 0.2, c.z, ult ? 24 : 10, 0.4, 0.2, 0.3, 0.02);
                st.sound("entity.player.attack.knockback", c.x, c.y, c.z, 0.6, 1.4);
            }
            case "priest" -> {
                st.fx(ParticleTypes.TOTEM_OF_UNDYING, c.x, c.y + 0.2, c.z, ult ? 40 : 14, 0.35, 0.35, 0.3, 0.25);
                st.fx(ParticleTypes.HAPPY_VILLAGER, c.x, c.y, c.z, ult ? 16 : 6, 0.4, 0.4, 0.3, 0);
                st.sound(ult ? "block.bell.use" : "block.amethyst_block.chime", c.x, c.y, c.z, 0.8, 1.2);
            }
            case "guardian" -> {
                st.fx(ParticleTypes.ENCHANTED_HIT, c.x, c.y, c.z + 0.2, ult ? 36 : 12, 0.4, 0.4, 0.2, 0.15);
                st.fx(ParticleTypes.END_ROD, c.x, c.y, c.z, ult ? 26 : 8, 0.5, 0.5, 0.3, 0.05);
                st.sound("item.shield.block", c.x, c.y, c.z, 0.7, 1.0);
            }
            default -> {}
        }
    }
}
