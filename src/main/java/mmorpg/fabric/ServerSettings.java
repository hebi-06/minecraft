package mmorpg.fabric;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import net.fabricmc.loader.api.FabricLoader;

/**
 * 2026-12-22 서버 전체 설정 (관리자 명령어로 바꾸고 다시 켜도 남음): config/mmorpg.properties.
 * <ul>
 * <li>memoryFree — 사용자 "명령어에 기억 안찾아도 스킬 나가게 하는 것도 넣어줘": true 면 직업 스킬 칸이 기억 없이 레벨만으로 열림 (/rpg memory free · story)</li>
 * </ul>
 */
public final class ServerSettings {
    private ServerSettings() {}

    private static final Properties P = new Properties();
    private static boolean loaded;

    static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("mmorpg.properties");
    }

    private static void load() {
        if (loaded) return;
        loaded = true;
        try {
            Path f = file();
            if (!Files.exists(f)) return;
            try (InputStream in = Files.newInputStream(f)) {
                P.load(in);
            }
        } catch (IOException | RuntimeException e) {
            Mmorpg.LOG.warn("[settings] could not read mmorpg.properties: {}", e.toString());
        }
    }

    public static synchronized boolean flag(String key) {
        load();
        return Boolean.parseBoolean(P.getProperty(key, "false").trim());
    }

    public static synchronized void set(String key, boolean value) {
        load();
        P.setProperty(key, String.valueOf(value));
        try {
            Path f = file();
            Files.createDirectories(f.getParent());
            try (OutputStream out = Files.newOutputStream(f)) {
                P.store(out, "mmorpg server settings");
            }
        } catch (IOException | RuntimeException e) {
            Mmorpg.LOG.warn("[settings] could not write mmorpg.properties: {}", e.toString());
        }
    }
}
