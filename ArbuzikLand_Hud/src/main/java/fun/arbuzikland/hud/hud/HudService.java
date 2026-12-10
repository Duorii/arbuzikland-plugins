package fun.arbuzikland.hud.hud;

import fun.arbuzikland.hud.ArbuzikHud;
import fun.arbuzikland.hud.util.Messages;
import io.papermc.paper.scoreboard.numbers.NumberFormat;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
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
import java.util.Map;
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
        long slices = plugin.slices().lookOnline(player.getUniqueId());
        int ping = player.getPing();
        double tps = Bukkit.getTPS()[0];
        ZonedDateTime now = ZonedDateTime.now(zone);
        return TagResolver.resolver(
                Placeholder.unparsed("player", player.getName()),
                Placeholder.component("rank", rank(player)),
                Placeholder.unparsed("coins", Messages.money(plugin.vault().balance(player))),
                Placeholder.unparsed("slices", slices < 0 ? "—" : Messages.number(slices)),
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
        return groupOrder(plugin.vault().primaryGroup(player));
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

    public Component rank(Player player) {
        String group = plugin.vault().primaryGroup(player);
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
