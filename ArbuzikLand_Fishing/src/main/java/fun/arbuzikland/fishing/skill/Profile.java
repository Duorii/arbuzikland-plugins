package fun.arbuzikland.fishing.skill;

import fun.arbuzikland.fishing.model.CollectionEntry;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Рыбацкий профиль игрока. Живёт в памяти, меняется только в главном потоке; в базу пишется очередью. */
public final class Profile {

    private final UUID uuid;
    private String name;
    private long xp;
    private final EnumMap<Skill, Integer> skills = new EnumMap<>(Skill.class);
    private long caught;
    private double totalWeight;
    private long earned;
    private int legendaries;
    private int tournamentWins;
    private final Map<String, CollectionEntry> collection = new HashMap<>();

    public Profile(UUID uuid, String name) {
        this.uuid = uuid;
        this.name = name;
    }

    public UUID uuid() { return uuid; }
    public String name() { return name; }
    public void name(String n) { this.name = n; }
    public long xp() { return xp; }
    public void xp(long v) { this.xp = Math.max(0, v); }
    public int level() { return Levels.level(xp); }
    public long caught() { return caught; }
    public void caught(long v) { this.caught = v; }
    public double totalWeight() { return totalWeight; }
    public void totalWeight(double v) { this.totalWeight = v; }
    public long earned() { return earned; }
    public void earned(long v) { this.earned = v; }
    public int legendaries() { return legendaries; }
    public void legendaries(int v) { this.legendaries = v; }
    public int tournamentWins() { return tournamentWins; }
    public void tournamentWins(int v) { this.tournamentWins = v; }
    public Map<String, CollectionEntry> collection() { return collection; }

    public int skill(Skill s) {
        return skills.getOrDefault(s, 0);
    }

    public void skill(Skill s, int v) {
        skills.put(s, Math.max(0, Math.min(Skill.MAX, v)));
    }

    public int spentPoints() {
        int sum = 0;
        for (int v : skills.values()) {
            sum += v;
        }
        return sum;
    }

    /** Свободные очки: по одному за каждый уровень после первого. */
    public int freePoints() {
        return Math.max(0, level() - 1 - spentPoints());
    }

    public double bonus(Skill s) {
        return skill(s) * s.perLevel();
    }

    public String skillsString() {
        StringBuilder b = new StringBuilder();
        for (Skill s : Skill.values()) {
            int v = skill(s);
            if (v > 0) {
                if (b.length() > 0) {
                    b.append(',');
                }
                b.append(s.key()).append('=').append(v);
            }
        }
        return b.toString();
    }

    public void parseSkills(String raw) {
        skills.clear();
        if (raw == null || raw.isBlank()) {
            return;
        }
        for (String part : raw.split(",")) {
            String[] kv = part.split("=");
            if (kv.length != 2) {
                continue;
            }
            Skill s = Skill.parse(kv[0].trim());
            if (s != null) {
                try {
                    skill(s, Integer.parseInt(kv[1].trim()));
                } catch (NumberFormatException ignored) {
                    // битая строка — пропускаем
                }
            }
        }
    }

    public void resetSkills() {
        skills.clear();
    }
}
