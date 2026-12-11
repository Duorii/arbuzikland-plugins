package fun.arbuzikland.fishing.tournament;

import fun.arbuzikland.fishing.ArbuzikFishing;
import fun.arbuzikland.fishing.fish.CaughtFish;
import fun.arbuzikland.fishing.skill.Profile;
import fun.arbuzikland.fishing.storage.FishingStorage;
import fun.arbuzikland.fishing.util.Fmt;
import fun.arbuzikland.fishing.util.Settings;
import fun.arbuzikland.fishing.util.Text;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.time.Duration;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Турнир рыбаков по расписанию (по умолчанию каждые 3 часа, 20 минут).
 * Очки — общий вес улова (или самая тяжёлая рыба / количество — config.yml).
 */
public final class TournamentManager {

    public static final class Score {
        public final UUID uuid;
        public String name;
        public double total;
        public double biggest;
        public String biggestFish = "";
        public int count;

        Score(UUID uuid, String name) {
            this.uuid = uuid;
            this.name = name;
        }

        public double value(Settings.TournamentMode mode) {
            return switch (mode) {
                case TOTAL_WEIGHT -> total;
                case BIGGEST -> biggest;
                case COUNT -> count;
            };
        }
    }

    private final ArbuzikFishing plugin;
    private BukkitTask task;
    private long nextStart;
    private final Set<Long> announced = new HashSet<>();

    private boolean running;
    private long id;
    private long startedAt;
    private long endsAt;
    private Settings.TournamentMode mode;
    private final Map<UUID, Score> scores = new HashMap<>();
    private final BossBar bar = BossBar.bossBar(Component.empty(), 1f, BossBar.Color.BLUE, BossBar.Overlay.PROGRESS);
    private final Map<UUID, BossBar> personal = new HashMap<>();

    public TournamentManager(ArbuzikFishing plugin, long lastId) {
        this.plugin = plugin;
        this.id = lastId;
    }

    public void start() {
        nextStart = computeNext(System.currentTimeMillis());
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 20L);
    }

    public void stop() {
        if (task != null) {
            task.cancel();
        }
        if (running) {
            finish(false);
        }
    }

    /** Пересчитать расписание (после перезагрузки конфига). */
    public void reschedule() {
        nextStart = computeNext(System.currentTimeMillis());
        announced.clear();
    }

    public long computeNext(long now) {
        Settings.Tournament t = plugin.settings().tournament();
        ZonedDateTime z = ZonedDateTime.ofInstant(java.time.Instant.ofEpochMilli(now), t.zone());
        ZonedDateTime day = z.toLocalDate().atStartOfDay(t.zone());
        ZonedDateTime cand = day.plusMinutes(t.offsetMinutes() % (t.everyHours() * 60L));
        while (!cand.toInstant().isAfter(z.toInstant())) {
            cand = cand.plusHours(t.everyHours());
        }
        return cand.toInstant().toEpochMilli();
    }

    public boolean running() { return running; }
    public long nextStart() { return nextStart; }
    public long endsAt() { return endsAt; }
    public Settings.TournamentMode mode() { return running ? mode : plugin.settings().tournament().mode(); }

    public List<Score> ranking() {
        Settings.TournamentMode m = mode();
        List<Score> l = new ArrayList<>(scores.values());
        l.sort(Comparator.comparingDouble((Score s) -> s.value(m)).reversed().thenComparingInt(s -> -s.count));
        return l;
    }

    public Score score(UUID id) {
        return scores.get(id);
    }

    private void tick() {
        Settings.Tournament t = plugin.settings().tournament();
        long now = System.currentTimeMillis();
        if (running) {
            if (now >= endsAt) {
                finish(true);
            } else {
                updateBars(now);
            }
            return;
        }
        if (!t.enabled()) {
            return;
        }
        for (int m : t.announceBefore()) {
            long at = nextStart - m * 60_000L;
            if (now >= at && now < nextStart && announced.add(at)) {
                Bukkit.broadcast(Component.text()
                        .append(Component.text("◆ Турнир рыбаков ", Text.LAMP))
                        .append(Component.text("через " + m + " " + Text.plural(m, "минуту", "минуты", "минут")
                                + "! Готовьте удочки и приманку.", Text.CREAM))
                        .build());
            }
        }
        if (now >= nextStart) {
            nextStart = computeNext(now + 1000);
            announced.clear();
            if (Bukkit.getOnlinePlayers().size() < t.minPlayers()) {
                plugin.getLogger().info("Турнир пропущен: онлайн меньше " + t.minPlayers());
                return;
            }
            begin(t.durationMinutes());
        }
    }

    /** Начать турнир сейчас (по расписанию или командой). */
    public boolean begin(int minutes) {
        if (running) {
            return false;
        }
        running = true;
        id++;
        mode = plugin.settings().tournament().mode();
        startedAt = System.currentTimeMillis();
        endsAt = startedAt + minutes * 60_000L;
        scores.clear();
        Component title = Component.text("Турнир рыбаков!", Text.LAMP);
        Component sub = Component.text(minutes + " минут · побеждает " + mode.title(), Text.CREAM);
        for (Player p : Bukkit.getOnlinePlayers()) {
            p.showTitle(Title.title(title, sub, Title.Times.times(Duration.ofMillis(300), Duration.ofMillis(2500),
                    Duration.ofMillis(700))));
            p.playSound(p.getLocation(), Sound.EVENT_RAID_HORN, 0.5f, 1.4f);
            show(p);
        }
        List<Long> prizes = plugin.settings().tournament().prizes();
        Bukkit.broadcast(Component.text()
                .append(Component.text("◆ Турнир рыбаков начался! ", Text.LAMP))
                .append(Component.text("Побеждает " + mode.title() + ". Призы: ", Text.MUTED))
                .append(Component.text(prizesText(prizes), Text.COIN))
                .build());
        updateBars(System.currentTimeMillis());
        return true;
    }

    private static String prizesText(List<Long> prizes) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < prizes.size(); i++) {
            if (i > 0) b.append(", ");
            b.append(i + 1).append("-е — ").append(Text.coins(prizes.get(i)));
        }
        return b.toString();
    }

    public Long onCatch(Player p, CaughtFish f) {
        if (!running) {
            return null;
        }
        Score s = scores.computeIfAbsent(p.getUniqueId(), k -> new Score(k, p.getName()));
        s.name = p.getName();
        s.total += f.weight();
        s.count++;
        if (f.weight() > s.biggest) {
            s.biggest = f.weight();
            s.biggestFish = f.type().name();
        }
        updateBars(System.currentTimeMillis());
        return id;
    }

    public void onJoin(Player p) {
        if (running) {
            show(p);
        }
    }

    public void onQuit(Player p) {
        BossBar b = personal.remove(p.getUniqueId());
        if (b != null) {
            p.hideBossBar(b);
        }
    }

    private void show(Player p) {
        BossBar b = personal.computeIfAbsent(p.getUniqueId(),
                k -> BossBar.bossBar(Component.empty(), 1f, BossBar.Color.BLUE, BossBar.Overlay.PROGRESS));
        p.showBossBar(b);
    }

    private void updateBars(long now) {
        long left = Math.max(0, (endsAt - now) / 1000);
        float prog = (float) Math.max(0, Math.min(1, (endsAt - now) / (double) Math.max(1, endsAt - startedAt)));
        List<Score> rank = ranking();
        for (Player p : Bukkit.getOnlinePlayers()) {
            BossBar b = personal.get(p.getUniqueId());
            if (b == null) {
                continue;
            }
            int place = -1;
            for (int i = 0; i < rank.size(); i++) {
                if (rank.get(i).uuid.equals(p.getUniqueId())) {
                    place = i + 1;
                    break;
                }
            }
            Component you = place < 0
                    ? Component.text("лови первую рыбу!", Text.MUTED)
                    : Component.text("ты " + place + "-й · " + valueText(rank.get(place - 1)), place <= 3 ? Text.LAMP : Text.CREAM);
            b.name(Component.text()
                    .append(Component.text("Турнир рыбаков  ", Text.LAMP))
                    .append(Component.text(Fmt.clock(left) + "  ·  ", Text.CREAM))
                    .append(you)
                    .build());
            b.progress(prog);
        }
    }

    public String valueText(Score s) {
        return switch (mode()) {
            case TOTAL_WEIGHT -> Fmt.kg(s.total);
            case BIGGEST -> Fmt.kg(s.biggest);
            case COUNT -> s.count + " " + Text.plural(s.count, "рыба", "рыбы", "рыб");
        };
    }

    /** Закончить турнир: призы, объявление, запись в базу. */
    public void finish(boolean pay) {
        if (!running) {
            return;
        }
        running = false;
        for (Map.Entry<UUID, BossBar> e : personal.entrySet()) {
            Player p = Bukkit.getPlayer(e.getKey());
            if (p != null) {
                p.hideBossBar(e.getValue());
            }
        }
        personal.clear();
        List<Score> rank = ranking();
        List<Long> prizes = plugin.settings().tournament().prizes();
        long part = plugin.settings().tournament().participation();
        List<FishingStorage.TournamentRow> rows = new ArrayList<>();
        for (int i = 0; i < rank.size(); i++) {
            Score s = rank.get(i);
            long prize = (i < prizes.size() ? prizes.get(i) : 0) + part;
            if (pay && prize > 0 && plugin.economy().ready()) {
                plugin.economy().deposit(Bukkit.getOfflinePlayer(s.uuid), prize);
                Player p = Bukkit.getPlayer(s.uuid);
                if (p != null) {
                    p.sendMessage(Component.text()
                            .append(Component.text("Турнир: ты " + (i + 1) + "-й из " + rank.size() + ". ", Text.CREAM))
                            .append(Component.text("Награда: " + Text.coins(prize), Text.COIN))
                            .build());
                }
            }
            rows.add(new FishingStorage.TournamentRow(s.uuid, s.name, s.value(mode), s.count, i + 1, pay ? prize : 0));
        }
        if (!rank.isEmpty() && pay) {
            Score w = rank.getFirst();
            Profile prof = plugin.profileOf(w.uuid, w.name);
            prof.tournamentWins(prof.tournamentWins() + 1);
            plugin.storage().saveProfile(prof);
        }
        plugin.storage().saveTournament(id, startedAt, System.currentTimeMillis(), mode.name().toLowerCase(), rows);

        Bukkit.broadcast(Component.text("◆ Турнир рыбаков окончен!", Text.LAMP));
        if (rank.isEmpty()) {
            Bukkit.broadcast(Text.line("Никто ничего не поймал. Рыба сегодня отдыхала.", Text.MUTED));
        } else {
            String[] medals = {"1.", "2.", "3."};
            for (int i = 0; i < Math.min(3, rank.size()); i++) {
                Score s = rank.get(i);
                Bukkit.broadcast(Component.text()
                        .append(Component.text("  " + medals[i] + " ", i == 0 ? Text.LAMP : Text.CREAM))
                        .append(Component.text(s.name, Text.CREAM))
                        .append(Component.text(" — " + valueText(s) + (s.biggestFish.isEmpty() ? ""
                                : " (лучшая: " + s.biggestFish + ", " + Fmt.kg(s.biggest) + ")"), Text.MUTED))
                        .build());
            }
            Player winner = Bukkit.getPlayer(rank.getFirst().uuid);
            if (winner != null && pay) {
                winner.showTitle(Title.title(Component.text("Победа!", Text.LAMP),
                        Component.text("Лучший рыбак турнира", Text.CREAM)));
                winner.playSound(winner.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
            }
        }
        scores.clear();
    }
}
