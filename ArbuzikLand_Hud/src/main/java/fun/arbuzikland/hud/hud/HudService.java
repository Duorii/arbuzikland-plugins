package fun.arbuzikland.hud.hud;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.format.ShadowColor;
import org.bukkit.NamespacedKey;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import java.util.Map;
import fun.arbuzikland.hud.ArbuzikHud;
import fun.arbuzikland.hud.util.Messages;
import io.papermc.paper.scoreboard.numbers.NumberFormat;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Score;
import org.bukkit.scoreboard.Scoreboard;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

/**
 * Скорборд (личный для каждого игрока) и TAB: шапка, подвал, имена и порядок по рангам.
 * Всё работает в главном потоке: только чтение кэшей и отправка пакетов, без тяжёлых операций.
 */
public final class HudService {

    private static final String OBJECTIVE = "arbuzik_hud";
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM");

    private final ArbuzikHud plugin;
    private final NamespacedKey hiddenKey;
    private final Map<UUID, PlayerHud> huds = new HashMap<>();

    private BukkitTask updateTask;
    private BukkitTask animTask;
    private double phase = -1.0;

    // настройки из config.yml
    private boolean sidebarEnabled;
    private boolean tabEnabled;
    private String title;
    private List<String> lines;
    private String header;
    private String footer;
    private String nameFormat;
    private ZoneId zone;
    private ZonedDateTime wipeAt;

    public HudService(ArbuzikHud plugin) {
        this.plugin = plugin;
        this.hiddenKey = new NamespacedKey(plugin, "sidebar_hidden");
        readConfig();
    }

    public void start() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            add(p);
        }
        scheduleTasks();
    }

    public void stop() {
        cancelTasks();
        for (Player p : Bukkit.getOnlinePlayers()) {
            remove(p);
        }
        huds.clear();
    }

    public void reload() {
        cancelTasks();
        for (Player p : Bukkit.getOnlinePlayers()) {
            remove(p);
        }
        huds.clear();
        readConfig();
        for (Player p : Bukkit.getOnlinePlayers()) {
            add(p);
        }
        scheduleTasks();
    }

    private void scheduleTasks() {
        long every = Math.max(1, plugin.getConfig().getLong("update-ticks", 20));
        long anim = Math.max(1, plugin.getConfig().getLong("title-animation-ticks", 2));
        updateTask = Bukkit.getScheduler().runTaskTimer(plugin, this::updateAll, every, every);
        animTask = Bukkit.getScheduler().runTaskTimer(plugin, this::animate, anim, anim);
    }

    private void cancelTasks() {
        if (updateTask != null) {
            updateTask.cancel();
        }
        if (animTask != null) {
            animTask.cancel();
        }
    }

    private void readConfig() {
        FileConfiguration c = plugin.getConfig();
        sidebarEnabled = c.getBoolean("scoreboard.enabled", true);
        tabEnabled = c.getBoolean("tab.enabled", true);
        title = c.getString("scoreboard.title", "ARBUZIK LAND");
        lines = new ArrayList<>(c.getStringList("scoreboard.lines"));
        if (lines.size() > 15) {
            plugin.getLogger().warning("В скорборде больше 15 строк, лишние не влезут на экран.");
            lines = new ArrayList<>(lines.subList(0, 15));
        }
        header = String.join("\n", c.getStringList("tab.header"));
        footer = String.join("\n", c.getStringList("tab.footer"));
        nameFormat = c.getString("tab.name-format", "<rank> <white><player>");

        String tz = c.getString("timezone", "");
        try {
            zone = tz == null || tz.isBlank() ? ZoneId.systemDefault() : ZoneId.of(tz);
        } catch (Exception e) {
            plugin.getLogger().warning("Не понял часовой пояс «" + tz + "», беру часовой пояс сервера.");
            zone = ZoneId.systemDefault();
        }
        String wipe = c.getString("season.wipe-date", "");
        wipeAt = null;
        if (wipe != null && !wipe.isBlank()) {
            try {
                wipeAt = LocalDateTime.parse(wipe).atZone(zone);
            } catch (Exception e) {
                plugin.getLogger().warning("Не понял дату вайпа «" + wipe + "», нужен формат 2027-01-01T18:00.");
            }
        }
    }

    // ---------------------------------------------------------------- игроки

    public void add(Player player) {
        remove(player);
        PlayerHud hud = new PlayerHud();
        hud.hidden = player.getPersistentDataContainer().has(hiddenKey, PersistentDataType.BYTE);
        hud.modded = plugin.bridge() != null && plugin.bridge().hasMod(player);
        huds.put(player.getUniqueId(), hud);
        if (sidebarEnabled) {
            Scoreboard board = Objects.requireNonNull(Bukkit.getScoreboardManager()).getNewScoreboard();
            Objective obj = board.registerNewObjective(OBJECTIVE, Criteria.DUMMY, Component.text("Arbuzik Land"));
            obj.numberFormat(NumberFormat.blank());
            obj.setDisplaySlot(hud.sidebarVisible() ? DisplaySlot.SIDEBAR : null);
            hud.board = board;
            hud.objective = obj;
            player.setScoreboard(board);
        }
        update(player, hud);
        renderAnimated(player, hud);
    }

    public void remove(Player player) {
        PlayerHud hud = huds.remove(player.getUniqueId());
        if (hud != null && hud.board != null && player.getScoreboard() == hud.board) {
            player.setScoreboard(Objects.requireNonNull(Bukkit.getScoreboardManager()).getMainScoreboard());
        }
        if (hud != null && tabEnabled) {
            player.sendPlayerListHeaderAndFooter(Component.empty(), Component.empty());
        }
    }

    /** Переключить скорборд. Возвращает true, если теперь он виден. */
    public boolean toggleSidebar(Player player) {
        PlayerHud hud = huds.get(player.getUniqueId());
        boolean nowHidden = hud == null || !hud.hidden;
        if (nowHidden) {
            player.getPersistentDataContainer().set(hiddenKey, PersistentDataType.BYTE, (byte) 1);
        } else {
            player.getPersistentDataContainer().remove(hiddenKey);
        }
        if (hud != null) {
            hud.hidden = nowHidden;
            if (hud.objective != null) {
                hud.objective.setDisplaySlot(hud.sidebarVisible() ? DisplaySlot.SIDEBAR : null);
            }
        }
        return !nowHidden;
    }

    // ---------------------------------------------------------------- обновление

    private void updateAll() {
        plugin.stats().tick();
        for (Player p : Bukkit.getOnlinePlayers()) {
            PlayerHud hud = huds.get(p.getUniqueId());
            if (hud != null) {
                update(p, hud);
            }
        }
        plugin.bridge().tick();
        nametags();
    }

    // ---------------------------------------------------------------- ник над головой

    private static final String TEAM_PREFIX = "arbz_";

    /**
     * Над головой: плашка ранга/роли картинкой перед ником. Делается командами скорборда
     * (префикс команды), поэтому видна всем без отдельного пакета; картинка — шрифт мода.
     * У каждого игрока свой скорборд (для HUD) — команды заводим в каждом.
     */
    private void nametags() {
        if (!plugin.getConfig().getBoolean("nametags.enabled", true)) {
            return;
        }
        java.util.Set<Scoreboard> boards = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        for (Player p : Bukkit.getOnlinePlayers()) {
            boards.add(p.getScoreboard());
        }
        Map<String, Component> prefixes = new HashMap<>();
        for (Player t : Bukkit.getOnlinePlayers()) {
            prefixes.put(t.getName(), nametagPrefix(t));
        }
        for (Scoreboard board : boards) {
            for (org.bukkit.scoreboard.Team team : new ArrayList<>(board.getTeams())) {
                if (team.getName().startsWith(TEAM_PREFIX) && !prefixes.containsKey(team.getName().substring(TEAM_PREFIX.length()))) {
                    team.unregister();
                }
            }
            prefixes.forEach((name, prefix) -> {
                org.bukkit.scoreboard.Team team = board.getTeam(TEAM_PREFIX + name);
                if (team == null) {
                    team = board.registerNewTeam(TEAM_PREFIX + name);
                }
                if (!prefix.equals(team.prefix())) {
                    team.prefix(prefix);
                }
                if (!team.hasEntry(name)) {
                    team.addEntry(name);
                }
            });
        }
    }

    /** Плашка над головой: картинка ранга/роли вплотную к нику; у Крестьянина — только росток. */
    public Component nametagPrefix(Player player) {
        String glyph = rankIcon(player);
        Character c = glyph == null ? null : RANK_GLYPHS.get(glyph);
        if (c == null) {
            return Component.empty();
        }
        boolean basic = "sprout".equals(glyph);
        char ch = basic ? c : (char) (c + 0x10); // U+E020.. — плашки «значок + название»
        // без пробела: зазор даёт сам шрифт (1 px), с пробелом значок «отрывался» от ника
        return Component.text(String.valueOf(ch)).font(RANK_FONT).color(NamedTextColor.WHITE)
                .shadowColor(ShadowColor.none());
    }

    private void animate() {
        phase += 0.05;
        if (phase > 1.0) {
            phase = -1.0;
        }
        for (Player p : Bukkit.getOnlinePlayers()) {
            PlayerHud hud = huds.get(p.getUniqueId());
            if (hud != null && hud.resolver != null) {
                renderAnimated(p, hud);
            }
        }
    }

    /** Пересчитать плейсхолдеры, строки скорборда, имя и порядок в TAB. */
    private void update(Player player, PlayerHud hud) {
        hud.resolver = resolver(player);

        if (hud.objective != null && hud.sidebarVisible()) {
            for (int i = 0; i < lines.size(); i++) {
                Component line = Messages.MM.deserialize(lines.get(i), hud.resolver);
                if (i < hud.lines.size() && hud.lines.get(i).equals(line)) {
                    continue;
                }
                Score score = hud.objective.getScore("l" + i);
                score.setScore(lines.size() - i);
                score.customName(line);
                if (i < hud.lines.size()) {
                    hud.lines.set(i, line);
                } else {
                    hud.lines.add(line);
                }
            }
        }

        if (tabEnabled) {
            Component name = Messages.MM.deserialize(nameFormat, hud.resolver);
            if (!name.equals(player.playerListName())) {
                player.playerListName(name);
            }
            int order = order(player);
            if (player.getPlayerListOrder() != order) {
                player.setPlayerListOrder(order);
            }
        }
    }

    /** Части с переливающимся градиентом: заголовок скорборда и шапка/подвал TAB. */
    private void renderAnimated(Player player, PlayerHud hud) {
        String ph = String.format(Locale.ROOT, "%.2f", phase);
        if (hud.objective != null && hud.sidebarVisible()) {
            hud.objective.displayName(Messages.MM.deserialize(title.replace("<phase>", ph), hud.resolver));
        }
        if (tabEnabled && !hud.modded) {
            player.sendPlayerListHeaderAndFooter(
                    Messages.MM.deserialize(header.replace("<phase>", ph), hud.resolver),
                    Messages.MM.deserialize(footer.replace("<phase>", ph), hud.resolver));
        }
    }

    private TagResolver resolver(Player player) {
        long slices = plugin.slices().cached(player.getUniqueId());
        int ping = player.getPing();
        double tps = Bukkit.getTPS()[0];
        ZonedDateTime now = ZonedDateTime.now(zone);
        return TagResolver.resolver(
                Placeholder.unparsed("player", player.getName()),
                Placeholder.component("rank", rankBadge(player)),
                Placeholder.unparsed("coins", Messages.money(plugin.vault().balance(player))),
                Placeholder.unparsed("slices", slices < 0 ? "…" : Messages.number(slices)),
                Placeholder.unparsed("online", String.valueOf(Bukkit.getOnlinePlayers().size())),
                Placeholder.unparsed("max_online", String.valueOf(Bukkit.getMaxPlayers())),
                Placeholder.component("ping", Component.text(ping + " мс",
                        ping < 80 ? NamedTextColor.GREEN : ping < 160 ? NamedTextColor.YELLOW : NamedTextColor.RED)),
                Placeholder.component("tps", Component.text(String.format(Locale.ROOT, "%.1f", Math.min(20.0, tps)),
                        tps >= 18 ? NamedTextColor.GREEN : tps >= 15 ? NamedTextColor.YELLOW : NamedTextColor.RED)),
                Placeholder.unparsed("world", player.getWorld().getName()),
                Placeholder.component("wipe", wipe(now)),
                Placeholder.unparsed("time", TIME.format(now)),
                Placeholder.unparsed("date", DATE.format(now)),
                Placeholder.unparsed("season", String.valueOf(plugin.getConfig().getInt("season.number", 1))));
    }

    public ZoneId zone() {
        return zone;
    }

    /** Когда вайп, мс Unix; 0 — не задан. */
    public long wipeAtMillis() {
        return wipeAt == null ? 0 : wipeAt.toInstant().toEpochMilli();
    }

    /** Место в TAB: больше — выше. */
    public int order(Player player) {
        return groupOrder(rankKey(player));
    }

    /** У игрока стоит мод лаунчера: он сам рисует HUD и TAB, ванильные прячем. */
    public void setModded(Player player, boolean modded) {
        PlayerHud hud = huds.get(player.getUniqueId());
        if (hud == null) {
            return;
        }
        hud.modded = modded;
        if (hud.objective != null) {
            hud.objective.setDisplaySlot(hud.sidebarVisible() ? DisplaySlot.SIDEBAR : null);
        }
        if (modded && tabEnabled) {
            player.sendPlayerListHeaderAndFooter(Component.empty(), Component.empty());
        }
    }

    // ---- ранги и роли из ArbuzikLand_Ranks (он кладёт их в PDC игрока) ----
    private static final NamespacedKey PDC_RANK = new NamespacedKey("arbuzikland", "rank");
    private static final NamespacedKey PDC_RANK_GLYPH = new NamespacedKey("arbuzikland", "rank_glyph");
    private static final NamespacedKey PDC_ROLE = new NamespacedKey("arbuzikland", "role");
    private static final NamespacedKey PDC_ROLE_GLYPH = new NamespacedKey("arbuzikland", "role_glyph");
    /** Картинки значков — шрифт arbuzik:ranks из мода (см. ArbuzikLand_Ranks/tools/gen_art.py). */
    private static final Key RANK_FONT = Key.key("arbuzik", "ranks");
    private static final Map<String, Character> RANK_GLYPHS = Map.ofEntries(
            Map.entry("sprout", '\uE010'), Map.entry("sword", '\uE011'), Map.entry("shield", '\uE012'),
            Map.entry("scroll", '\uE013'), Map.entry("rune", '\uE014'),
            Map.entry("youtube", '\uE015'), Map.entry("tiktok", '\uE016'), Map.entry("twitch", '\uE017'),
            Map.entry("admin", '\uE018'), Map.entry("moder", '\uE019'), Map.entry("helper", '\uE01A'));

    /**
     * Ключ раздела groups: роль (Админ, Ютуб…), иначе донат-ранг из ArbuzikLand_Ranks,
     * иначе основная группа LuckPerms. Ранг по умолчанию — раздел default.
     */
    public String rankKey(Player player) {
        PersistentDataContainer pdc = player.getPersistentDataContainer();
        ConfigurationSection groups = plugin.getConfig().getConfigurationSection("groups");
        for (NamespacedKey k : new NamespacedKey[]{PDC_ROLE, PDC_RANK}) {
            String id = pdc.get(k, PersistentDataType.STRING);
            if (id != null && groups != null && groups.isConfigurationSection(id)) {
                return id;
            }
        }
        return plugin.vault().primaryGroup(player);
    }

    /** Имя картинки значка (sword, moder…) или null: роль важнее ранга, потом icon из groups. */
    public String rankIcon(Player player) {
        PersistentDataContainer pdc = player.getPersistentDataContainer();
        String g = pdc.get(PDC_ROLE_GLYPH, PersistentDataType.STRING);
        if (g == null) {
            g = pdc.get(PDC_RANK_GLYPH, PersistentDataType.STRING);
        }
        if (g == null) {
            g = plugin.getConfig().getString("groups." + rankKey(player) + ".icon");
        }
        return g == null || g.isBlank() ? null : g;
    }

    /** Ранг картинкой-плашкой (значок + название) для ванильного TAB и скорборда; без значка — текстом. */
    public Component rankBadge(Player player) {
        String glyph = rankIcon(player);
        Character c = glyph == null ? null : RANK_GLYPHS.get(glyph);
        if (c == null) {
            return rank(player);
        }
        return Component.text(String.valueOf((char) (c + 0x10))).font(RANK_FONT).color(NamedTextColor.WHITE)
                .shadowColor(ShadowColor.none());
    }

    private static final NamespacedKey PDC_ROLE_NAME = new NamespacedKey("arbuzikland", "role_name");
    private static final NamespacedKey PDC_ROLE_COLOR = new NamespacedKey("arbuzikland", "role_color");
    private static final NamespacedKey PDC_RANK_NAME = new NamespacedKey("arbuzikland", "rank_name");
    private static final NamespacedKey PDC_RANK_COLOR = new NamespacedKey("arbuzikland", "rank_color");

    public Component rank(Player player) {
        // роль или донат-ранг из ArbuzikLand_Ranks — его имя и цвет важнее старого конфига
        PersistentDataContainer pdc = player.getPersistentDataContainer();
        String key = rankKey(player);
        ConfigurationSection gs = plugin.getConfig().getConfigurationSection("groups");
        boolean configured = gs != null && gs.isConfigurationSection(key) && !"default".equals(key);
        if (!configured) {
            for (NamespacedKey[] k : new NamespacedKey[][]{{PDC_ROLE_NAME, PDC_ROLE_COLOR}, {PDC_RANK_NAME, PDC_RANK_COLOR}}) {
                String name = pdc.get(k[0], PersistentDataType.STRING);
                if (name != null) {
                    net.kyori.adventure.text.format.TextColor col =
                            net.kyori.adventure.text.format.TextColor.fromHexString(pdc.getOrDefault(k[1], PersistentDataType.STRING, "#FFFFFF"));
                    return Component.text(name, col == null ? NamedTextColor.WHITE : col);
                }
            }
        }
        String group = key;
        ConfigurationSection groups = plugin.getConfig().getConfigurationSection("groups");
        if (groups != null && groups.isConfigurationSection(group)) {
            return Messages.MM.deserialize(groups.getString(group + ".display", group));
        }
        String prefix = plugin.vault().prefix(player).trim();
        if (!prefix.isEmpty()) {
            return LegacyComponentSerializer.legacyAmpersand().deserialize(prefix.replace('§', '&'));
        }
        if (groups != null && groups.isConfigurationSection("default")) {
            return Messages.MM.deserialize(groups.getString("default.display", "Игрок"));
        }
        return Component.text(group, NamedTextColor.GRAY);
    }

    private int groupOrder(String group) {
        FileConfiguration c = plugin.getConfig();
        if (c.isConfigurationSection("groups." + group)) {
            return c.getInt("groups." + group + ".order", 0);
        }
        return c.getInt("groups.default.order", 0);
    }

    private Component wipe(ZonedDateTime now) {
        if (wipeAt == null) {
            return Component.text("—");
        }
        Duration left = Duration.between(now, wipeAt);
        if (left.isNegative() || left.isZero()) {
            return Messages.MM.deserialize(plugin.getConfig().getString("season.wipe-now", "скоро!"));
        }
        long days = left.toDays();
        long hours = left.toHoursPart();
        long minutes = left.toMinutesPart();
        if (days > 0) {
            return Component.text(days + "д " + hours + "ч");
        }
        if (hours > 0) {
            return Component.text(hours + "ч " + minutes + "м");
        }
        return Component.text(Math.max(1, minutes) + "м");
    }

    private static final class PlayerHud {
        Scoreboard board;
        Objective objective;
        TagResolver resolver;
        boolean hidden;
        boolean modded;
        final List<Component> lines = new ArrayList<>();

        boolean sidebarVisible() {
            return !hidden && !modded;
        }
    }
}
