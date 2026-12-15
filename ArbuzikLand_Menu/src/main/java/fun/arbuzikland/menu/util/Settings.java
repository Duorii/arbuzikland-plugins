package fun.arbuzikland.menu.util;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.logging.Logger;

/** Настройки из config.yml, прочитанные один раз (и заново по /menu reload). */
public final class Settings {

    public enum VisualMode { AUTO, ALWAYS, NEVER }

    /** Что делает кнопка. */
    public record Action(Type type, String value) {
        public enum Type { COMMAND, MENU, URL, CLOSE }

        public static Action parse(String raw, Logger log, String where) {
            if (raw == null || raw.isBlank()) {
                return null;
            }
            String s = raw.strip();
            if (s.equalsIgnoreCase("close")) {
                return new Action(Type.CLOSE, "");
            }
            int colon = s.indexOf(':');
            if (colon > 0) {
                String kind = s.substring(0, colon).toLowerCase(Locale.ROOT);
                String value = s.substring(colon + 1).strip();
                switch (kind) {
                    case "command", "cmd" -> {
                        return new Action(Type.COMMAND, value.startsWith("/") ? value.substring(1) : value);
                    }
                    case "menu" -> {
                        return new Action(Type.MENU, value.toLowerCase(Locale.ROOT));
                    }
                    case "url", "http", "https" -> {
                        return new Action(Type.URL, kind.equals("url") ? value : s);
                    }
                    default -> { }
                }
            }
            log.warning("Непонятное действие «" + raw + "» у " + where + " — ожидается command:/menu:/url:/close");
            return null;
        }
    }

    /** Кнопка меню. */
    public record Button(String id, int slot, String icon, Material material, String name, List<String> lore,
                         Action left, Action right, String hint, String rightHint,
                         String requiresPlugin, String permission) {}

    private final VisualMode visuals;
    private final boolean sounds;
    private final String titleMain;
    private final String titleWarps;
    private final String titleStats;
    private final Button profile;
    private final List<Button> buttons;
    private final List<Button> warps;
    private final FileConfiguration cfg;

    public Settings(FileConfiguration cfg, Logger log) {
        this.cfg = cfg;
        VisualMode v;
        try {
            v = VisualMode.valueOf(cfg.getString("visuals", "auto").toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            v = VisualMode.AUTO;
        }
        visuals = v;
        sounds = cfg.getBoolean("sounds", true);
        titleMain = cfg.getString("titles.main", "Навигация");
        titleWarps = cfg.getString("titles.warps", "Варпы");
        titleStats = cfg.getString("titles.stats", "Статистика сезона");

        ConfigurationSection ps = cfg.getConfigurationSection("profile");
        profile = ps == null ? null : new Button("profile", ps.getInt("slot", 4), "profile", Material.PLAYER_HEAD,
                ps.getString("name", "<player>"), ps.getStringList("lore"),
                Action.parse(ps.getString("action"), log, "profile"), null,
                ps.getString("hint", ""), "", null, null);
        buttons = readButtons(cfg.getConfigurationSection("buttons"), log, "buttons");
        warps = readButtons(cfg.getConfigurationSection("warps"), log, "warps");
    }

    private static List<Button> readButtons(ConfigurationSection root, Logger log, String path) {
        List<Button> out = new ArrayList<>();
        if (root == null) {
            return out;
        }
        for (String id : root.getKeys(false)) {
            ConfigurationSection s = root.getConfigurationSection(id);
            if (s == null) {
                continue;
            }
            String where = path + "." + id;
            int slot = s.getInt("slot", -1);
            if (slot < 0 || slot >= 54) {
                log.warning("У " + where + " нет ячейки slot (0–53) — кнопка пропущена");
                continue;
            }
            Material mat = Material.matchMaterial(s.getString("material", "PAPER"));
            if (mat == null || !mat.isItem() || mat.isAir()) {
                log.warning("Неизвестный material у " + where + " — будет бумага");
                mat = Material.PAPER;
            }
            Action left = Action.parse(s.getString("left", s.getString("action")), log, where);
            Action right = Action.parse(s.getString("right"), log, where);
            String perm = s.getString("permission", "");
            String req = s.getString("requires-plugin", "");
            out.add(new Button(id, slot, s.getString("icon", id), mat, s.getString("name", id), s.getStringList("lore"),
                    left, right, s.getString("hint", ""), s.getString("right-hint", ""),
                    req.isBlank() ? null : req, perm.isBlank() ? null : perm));
        }
        return out;
    }

    public VisualMode visuals() { return visuals; }
    public boolean sounds() { return sounds; }
    public String titleMain() { return titleMain; }
    public String titleWarps() { return titleWarps; }
    public String titleStats() { return titleStats; }
    public Button profile() { return profile; }
    public List<Button> buttons() { return buttons; }
    public List<Button> warps() { return warps; }

    public String message(String key, String def) {
        return cfg.getString("messages." + key, def);
    }
}
