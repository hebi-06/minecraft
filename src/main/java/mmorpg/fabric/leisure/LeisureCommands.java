package mmorpg.fabric.leisure;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import java.util.ArrayList;
import java.util.List;
import mmorpg.core.Leisure;
import mmorpg.fabric.Notify;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.item.ItemStack;

/**
 * 2026-12-27 여가 명령어: /도감 (/dex) · /낚시 (/fishing — 숙련 · 하는 법) · /요리 (/cook — 재료가 있는 요리), 관리자 /leisure give · rod · catch (다음 물고기) ·
 * fill (도감 모두) · reset · xp · fisher (그 섬 항구에 어부) · node (발밑에 채집 지점) · school (눈앞 물에 물고기 떼).
 */
final class LeisureCommands {
    private LeisureCommands() {}

    static boolean admin(CommandSourceStack s) {
        return s.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
    }

    static final SuggestionProvider<CommandSourceStack> IDS = (c, b) -> {
        List<String> all = new ArrayList<>();
        for (String cat : Leisure.CATEGORIES) all.addAll(Leisure.entries(cat));
        all.add(LeisureItems.NET);
        return SharedSuggestionProvider.suggest(all, b);
    };
    static final SuggestionProvider<CommandSourceStack> FISH = (c, b) -> SharedSuggestionProvider.suggest(Leisure.entries("fish"), b);
    static final SuggestionProvider<CommandSourceStack> NODES = (c, b) -> SharedSuggestionProvider.suggest(Leisure.entries("gather"), b);

    static void init() {
        CommandRegistrationCallback.EVENT.register((d, access, env) -> {
            for (String name : List.of("도감", "dex")) {
                d.register(Commands.literal(name).executes(c -> {
                    LeisureMenus.openDex(c.getSource().getPlayerOrException());
                    return 1;
                }));
            }
            for (String name : List.of("낚시", "fishing")) {
                d.register(Commands.literal(name).executes(c -> {
                    status(c.getSource().getPlayerOrException());
                    return 1;
                }));
            }
            for (String name : List.of("요리", "cook")) {
                d.register(Commands.literal(name).executes(c -> {
                    Fisher.cook(c.getSource().getPlayerOrException());
                    return 1;
                }));
            }
            d.register(Commands.literal("leisure").requires(LeisureCommands::admin)
                    .then(Commands.literal("give").then(Commands.argument("id", StringArgumentType.word()).suggests(IDS)
                            .executes(c -> give(c, 1))
                            .then(Commands.argument("n", IntegerArgumentType.integer(1, 64)).executes(c -> give(c, IntegerArgumentType.getInteger(c, "n"))))))
                    .then(Commands.literal("rod").then(Commands.argument("tier", IntegerArgumentType.integer(0, 4)).executes(c -> {
                        ServerPlayer sp = c.getSource().getPlayerOrException();
                        mmorpg.fabric.ui.Inv.give(sp, LeisureItems.rod(IntegerArgumentType.getInteger(c, "tier")));
                        return 1;
                    })))
                    .then(Commands.literal("catch").then(Commands.argument("id", StringArgumentType.word()).suggests(FISH).executes(c -> {
                        String id = StringArgumentType.getString(c, "id");
                        if (Leisure.fishById(id) == null && Leisure.driftById(id) == null) return fail(c, "없는 물고기 · 표류물: " + id);
                        Fishing.forceNext = id;
                        return ok(c, "다음에 낚이는 것: " + Leisure.entryName(id));
                    })))
                    .then(Commands.literal("fill").executes(c -> {
                        ServerPlayer sp = c.getSource().getPlayerOrException();
                        LeisureData d2 = LeisureData.of(sp);
                        int n = 0;
                        for (String cat : Leisure.CATEGORIES) {
                            for (String id : Leisure.entries(cat)) {
                                Leisure.Fish f = Leisure.fishById(id);
                                if (d2.record(id, 1, f == null ? 0 : f.maxSize())) n++;
                            }
                        }
                        d2.save(sp);
                        LeisureStats.changed(sp);
                        return ok(c, "도감 " + n + "개를 채웠습니다 (보상은 도감 창에서)");
                    }))
                    .then(Commands.literal("reset").executes(c -> {
                        ServerPlayer sp = c.getSource().getPlayerOrException();
                        LeisureData.reset(sp);
                        LeisureStats.changed(sp);
                        return ok(c, "도감 · 숙련을 지웠습니다");
                    }))
                    .then(Commands.literal("xp").then(Commands.argument("kind", StringArgumentType.word()).suggests((c, b) -> SharedSuggestionProvider.suggest(
                            List.of("fish", "gather"), b)).then(Commands.argument("n", IntegerArgumentType.integer(0)).executes(c -> {
                                ServerPlayer sp = c.getSource().getPlayerOrException();
                                LeisureData d2 = LeisureData.of(sp);
                                long n = IntegerArgumentType.getInteger(c, "n");
                                if (StringArgumentType.getString(c, "kind").equals("gather")) d2.gatherXp = n;
                                else d2.fishXp = n;
                                d2.save(sp);
                                return ok(c, "낚시 Lv." + d2.fishLevel() + " · 채집 Lv." + d2.gatherLevel());
                            }))))
                    .then(Commands.literal("fisher").then(Commands.argument("island", StringArgumentType.word()).executes(c -> {
                        ServerPlayer sp = c.getSource().getPlayerOrException();
                        var npc = Fisher.testSpawn((ServerLevel) sp.level(), StringArgumentType.getString(c, "island"));
                        return npc == null ? fail(c, "그 섬 항구가 없습니다") : ok(c, "어부를 세웠습니다");
                    })))
                    .then(Commands.literal("node").then(Commands.argument("id", StringArgumentType.word()).suggests(NODES)
                            .executes(c -> node(c, false))
                            .then(Commands.literal("glow").executes(c -> node(c, true)))))
                    .then(Commands.literal("school").executes(c -> {
                        ServerPlayer sp = c.getSource().getPlayerOrException();
                        var at = FishSchools.waterNear((ServerLevel) sp.level(), sp);
                        if (at == null) return fail(c, "눈앞에 물이 없습니다");
                        FishSchools.testAdd((ServerLevel) sp.level(), at, 1200);
                        return ok(c, "물고기 떼");
                    })));
        });
    }

    static int give(CommandContext<CommandSourceStack> c, int n) throws CommandSyntaxException {
        ServerPlayer sp = c.getSource().getPlayerOrException();
        String id = StringArgumentType.getString(c, "id");
        ItemStack st = LeisureItems.stack(id, n);
        if (st.isEmpty()) return fail(c, "없는 아이템: " + id);
        mmorpg.fabric.ui.Inv.give(sp, st);
        return 1;
    }

    static int node(CommandContext<CommandSourceStack> c, boolean glow) throws CommandSyntaxException {
        ServerPlayer sp = c.getSource().getPlayerOrException();
        String id = StringArgumentType.getString(c, "id");
        if (Leisure.gatherById(id) == null) return fail(c, "없는 채집물: " + id);
        int i = Gathering.testSpot((ServerLevel) sp.level(), BlockPos.containing(sp.position()).relative(sp.getDirection(), 2), id, glow);
        return ok(c, "채집 지점 #" + i);
    }

    static int ok(CommandContext<CommandSourceStack> c, String s) {
        c.getSource().sendSystemMessage(Component.literal("§a[leisure] §f" + s));
        return 1;
    }

    static int fail(CommandContext<CommandSourceStack> c, String s) {
        c.getSource().sendSystemMessage(Component.literal("§c[leisure] " + s));
        return 0;
    }

    /** /낚시: 숙련 · 하는 법 */
    static void status(ServerPlayer sp) {
        LeisureData d = LeisureData.of(sp);
        long[] fp = Leisure.progress(d.fishXp), gp = Leisure.progress(d.gatherXp);
        Notify.say(sp, "§b[낚시] §f숙련 Lv." + d.fishLevel() + (fp[1] > 0 ? " §8(" + fp[0] + "/" + fp[1] + ")" : " §6MAX") + " §8· §a채집 §fLv." + d.gatherLevel()
                + (gp[1] > 0 ? " §8(" + gp[0] + "/" + gp[1] + ")" : " §6MAX") + " §8· §7도감 §f" + d.found.size());
        sp.sendSystemMessage(Component.literal("§7· 낚싯대는 §f항구의 어부§7 (처음 하나는 그냥) — 물가에서 §f우클릭§7으로 던지기"));
        sp.sendSystemMessage(Component.literal("§7· 찌가 잠기고 §e「!」§7가 뜨면 §f우클릭 §7→ §fShift §7를 누르면 초록 칸 →, 떼면 ← · 물고기를 칸 안에!"));
        sp.sendSystemMessage(Component.literal("§7· 섬 · 바다/민물 · 낮밤 · 날씨마다 다른 물고기 · 물 위 §b물고기 떼§7 근처는 빨리 묾 · §6폭포 밑 웅덩이§7엔 전설이…"));
        sp.sendSystemMessage(Component.literal("§7· 반짝이는 §a채집 지점§7은 꾹 눌러 캠 · §f/도감 §7· §f/요리"));
    }
}
