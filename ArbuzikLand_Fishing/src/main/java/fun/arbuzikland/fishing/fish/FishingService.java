package fun.arbuzikland.fishing.fish;

import fun.arbuzikland.fishing.util.CoreLink;
import fun.arbuzikland.fishing.ArbuzikFishing;
import fun.arbuzikland.fishing.model.CollectionEntry;
import fun.arbuzikland.fishing.model.FishRecord;
import fun.arbuzikland.fishing.model.FishType;
import fun.arbuzikland.fishing.model.Rarity;
import fun.arbuzikland.fishing.model.Water;
import fun.arbuzikland.fishing.rod.FishEnchant;
import fun.arbuzikland.fishing.rod.Gear;
import fun.arbuzikland.fishing.rod.GearItems;
import fun.arbuzikland.fishing.rod.RodData;
import fun.arbuzikland.fishing.skill.Levels;
import fun.arbuzikland.fishing.skill.Profile;
import fun.arbuzikland.fishing.skill.Skill;
import fun.arbuzikland.fishing.util.Fmt;
import fun.arbuzikland.fishing.util.Settings;
import fun.arbuzikland.fishing.util.Text;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.time.Duration;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/** Улов: кто клюнул, какого размера, что дать игроку, рекорды, коллекция, опыт, объявления. */
public final class FishingService {

    private final ArbuzikFishing plugin;

    public FishingService(ArbuzikFishing plugin) {
        this.plugin = plugin;
    }

    // ------------------------------------------------------------------ условия

    public static boolean isNight(World w) {
        long t = w.getTime() % 24000;
        return t >= 13000 && t < 23000;
    }

    public static boolean isRain(Location loc) {
        return loc.getWorld() != null && loc.getWorld().hasStorm();
    }

    private static boolean fits(FishType f, boolean night, boolean rain) {
        return switch (f.when()) {
            case ANY -> true;
            case DAY -> !night;
            case NIGHT -> night;
            case RAIN -> rain;
        };
    }

    // ------------------------------------------------------------------ бонусы

    /** Суммарная удача игрока с этой удочкой здесь и сейчас. */
    public double luck(Player p, ItemStack rod, RodData data, Profile prof, Water water, boolean night) {
        double v = data.luck(night, Gear.isSea(water)) + prof.bonus(Skill.LUCK);
        if (rod != null) {
            v += rod.getEnchantmentLevel(Enchantment.LUCK_OF_THE_SEA) * 0.04;
        }
        return v;
    }

    public double sizeBonus(RodData data, Profile prof) {
        return data.size() + prof.bonus(Skill.GIANT);
    }

    public double biteBonus(RodData data, Profile prof, boolean night) {
        return data.bite(night) + prof.bonus(Skill.PATIENCE);
    }

    /** Хватка (насколько медленнее срывается рыба), не больше 80 %. */
    public double hold(RodData data, Profile prof) {
        return Math.min(0.8, data.hold() + prof.bonus(Skill.STRENGTH));
    }

    // ------------------------------------------------------------------ бросок

    public CaughtFish roll(Player p, Location at, Water water, double luck, double size) {
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        boolean night = isNight(at.getWorld());
        boolean rain = isRain(at);
        Map<Rarity, List<FishType>> pools = new EnumMap<>(Rarity.class);
        double total = 0;
        double[] weights = new double[Rarity.values().length];
        for (Rarity r : Rarity.values()) {
            List<FishType> pool = new ArrayList<>();
            for (FishType f : plugin.catalog().in(water, r)) {
                if (fits(f, night, rain)) {
                    pool.add(f);
                }
            }
            if (pool.isEmpty()) {
                continue;
            }
            pools.put(r, pool);
            double w = r.weight() * Math.max(0.08, 1 + luck * r.luckFactor());
            weights[r.ordinal()] = w;
            total += w;
        }
        if (pools.isEmpty()) {
            return null;
        }
        double x = rnd.nextDouble(total);
        Rarity picked = null;
        for (Rarity r : Rarity.values()) {
            if (weights[r.ordinal()] <= 0) {
                continue;
            }
            picked = r;
            x -= weights[r.ordinal()];
            if (x < 0) {
                break;
            }
        }
        List<FishType> pool = pools.get(picked);
        FishType type = pool.get(rnd.nextInt(pool.size()));

        // чем больше бонус размера, тем ближе к верхней границе
        double u = rnd.nextDouble();
        double t = Math.pow(u, 1.8 / (1 + Math.max(0, size) * 3));
        double length = type.minLength() + (type.maxLength() - type.minLength()) * t;
        double weight = type.weightFor(length, rnd.nextDouble(-0.06, 0.06));
        double frac = type.sizeFraction(weight);
        boolean trophy = frac >= 0.95;
        Settings s = plugin.settings();
        double price = type.basePrice() * (0.5 + frac) * (trophy ? 1 + s.trophyBonus() : 1);
        return new CaughtFish(type, round1(length), round3(weight), Math.max(1, Math.round(price)), p.getName(),
                System.currentTimeMillis(), water, trophy);
    }

    private static double round1(double v) {
        return Math.round(v * 10) / 10.0;
    }

    private static double round3(double v) {
        return Math.round(v * 1000) / 1000.0;
    }

    // ------------------------------------------------------------------ награда

    /**
     * Рыба вытащена: выдать, записать в профиль, коллекцию, рекорды, турнир; объявить, если надо.
     */
    public void award(Player p, CaughtFish f, boolean extra) {
        Profile prof = plugin.profile(p);
        give(p, FishItems.create(f, plugin.models(), plugin.settings().tournament().zone()));

        // профиль и опыт
        int before = prof.level();
        prof.caught(prof.caught() + 1);
        CoreLink.stat(p.getUniqueId(), "fishing.caught", 1);
        CoreLink.record(p.getUniqueId(), "fishing.best_grams", Math.round(f.weight() * 1000));
        prof.totalWeight(prof.totalWeight() + f.weight());
        if (f.type().rarity() == Rarity.LEGENDARY) {
            prof.legendaries(prof.legendaries() + 1);
        }
        long xp = Math.round(f.type().rarity().xp() * (0.8 + 0.4 * f.type().sizeFraction(f.weight()))
                * plugin.settings().xpMultiplier());
        prof.xp(prof.xp() + Math.max(1, xp));
        int after = prof.level();

        // коллекция
        CollectionEntry e = prof.collection().get(f.type().id());
        boolean firstTime = e == null;
        boolean personalBest = false;
        if (e == null) {
            e = new CollectionEntry(0, 0, 0, System.currentTimeMillis());
            prof.collection().put(f.type().id(), e);
        }
        e.count++;
        if (f.weight() > e.bestWeight) {
            personalBest = !firstTime;
            e.bestWeight = f.weight();
            e.bestLength = f.length();
        }
        plugin.storage().saveCollection(p.getUniqueId(), f.type().id(), e);

        // рекорд сервера
        FishRecord old = plugin.records().get(f.type().id());
        boolean record = old == null || f.weight() > old.weight();
        if (record) {
            FishRecord r = new FishRecord(f.type().id(), p.getUniqueId(), p.getName(), f.length(), f.weight(),
                    System.currentTimeMillis());
            plugin.records().put(r.fish(), r);
            plugin.storage().saveRecord(r);
        }

        Long tournamentId = plugin.tournament().onCatch(p, f);
        plugin.storage().saveProfile(prof);
        plugin.storage().logCatch(p.getUniqueId(), p.getName(), f.type().id(), f.type().rarity().key(), f.water().key(),
                f.length(), f.weight(), f.price(), tournamentId);

        // игроку
        Component name = Component.text(f.type().name(), f.type().rarity().color())
                .hoverEvent(FishItems.create(f, plugin.models(), plugin.settings().tournament().zone()).asHoverEvent());
        Component line = Component.text()
                .append(Component.text(extra ? "И ещё одна! " : "Улов: ", Text.MUTED))
                .append(name)
                .append(Component.text(" · " + Fmt.cm(f.length()) + " · " + Fmt.kg(f.weight()), Text.CREAM))
                .append(Component.text(" · " + f.type().rarity().stars(), f.type().rarity().color()))
                .append(f.trophy() ? Component.text(" · трофей!", Text.LAMP) : Component.empty())
                .append(Component.text("  +" + xp + " опыта", Text.DIM))
                .build();
        p.sendMessage(line);
        if (firstTime) {
            p.sendMessage(Component.text()
                    .append(Component.text("✦ Новый вид в коллекции! ", Text.RIND))
                    .append(Component.text(collected(prof) + " из " + plugin.catalog().size(), Text.MUTED))
                    .build());
            plugin.sound(p, Sound.UI_TOAST_CHALLENGE_COMPLETE, 1.6f);
        } else if (personalBest) {
            p.sendMessage(Text.line("✦ Личный рекорд по виду «" + f.type().name() + "»!", Text.LAMP));
        }
        effects(p, f);

        if (after > before) {
            levelUp(p, prof, after);
        }
        announce(p, f, record && old != null);
    }

    public static int collected(Profile prof) {
        return prof.collection().size();
    }

    private void effects(Player p, CaughtFish f) {
        // перед игроком, а не в нём: иначе в первом лице частицы закрывают весь экран
        Location eye = p.getEyeLocation();
        org.bukkit.util.Vector dir = eye.getDirection().setY(0);
        Location l = eye.clone().add(0, -0.4, 0);
        if (dir.lengthSquared() > 1.0E-4) {
            l.add(dir.normalize().multiply(2.2));
        }
        switch (f.type().rarity()) {
            case COMMON, UNCOMMON -> plugin.sound(p, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.3f);
            case RARE -> {
                plugin.sound(p, Sound.ENTITY_PLAYER_LEVELUP, 1.6f);
                p.spawnParticle(Particle.HAPPY_VILLAGER, l, 10, 0.4, 0.3, 0.4);
            }
            case EPIC -> {
                plugin.sound(p, Sound.ENTITY_PLAYER_LEVELUP, 1.2f);
                p.getWorld().spawnParticle(Particle.WITCH, l, 30, 0.6, 0.6, 0.6, 0.1);
            }
            case LEGENDARY -> {
                p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
                p.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, l, 60, 0.6, 0.8, 0.6, 0.3);
                p.showTitle(Title.title(
                        Component.text(f.type().name(), f.type().rarity().color()).decorate(TextDecoration.BOLD),
                        Component.text("Легендарный улов! " + Fmt.kg(f.weight()), Text.CREAM),
                        Title.Times.times(Duration.ofMillis(200), Duration.ofMillis(2500), Duration.ofMillis(600))));
            }
        }
    }

    private void levelUp(Player p, Profile prof, int level) {
        p.showTitle(Title.title(
                Component.text("Уровень " + level, Text.RIND),
                Component.text("Рыбак растёт! Свободных очков навыков: " + prof.freePoints(), Text.CREAM),
                Title.Times.times(Duration.ofMillis(200), Duration.ofMillis(2000), Duration.ofMillis(500))));
        plugin.sound(p, Sound.ENTITY_PLAYER_LEVELUP, 1.0f);
        p.sendMessage(Component.text()
                .append(Component.text("Уровень рыбалки " + level + "! ", Text.RIND))
                .append(Component.text("Очко навыка ждёт в /рыбалка → Навыки.", Text.MUTED))
                .build());
        if (level >= Levels.MAX_LEVEL) {
            p.sendMessage(Text.line("Это максимум. Ты — легенда водоёмов Арбузик Ленда.", Text.LAMP));
        }
    }

    private void announce(Player p, CaughtFish f, boolean beatRecord) {
        Settings s = plugin.settings();
        Rarity r = f.type().rarity();
        Component fish = Component.text(f.type().name(), r.color())
                .hoverEvent(FishItems.create(f, plugin.models(), s.tournament().zone()).asHoverEvent());
        if ((r == Rarity.LEGENDARY && s.announceLegendary()) || (r == Rarity.EPIC && s.announceEpic())) {
            Component msg = Component.text()
                    .append(Component.text("◆ ", r.color()))
                    .append(Component.text(p.getName(), Text.CREAM))
                    .append(Component.text(" поймал " + r.accusative() + " рыбу ", Text.MUTED))
                    .append(fish)
                    .append(Component.text(" " + f.water().where() + " — " + Fmt.kg(f.weight()) + "!", Text.MUTED))
                    .build();
            Bukkit.broadcast(msg);
            for (Player o : Bukkit.getOnlinePlayers()) {
                if (o != p) {
                    o.playSound(o.getLocation(), Sound.BLOCK_NOTE_BLOCK_CHIME, 0.6f, r == Rarity.LEGENDARY ? 0.8f : 1.2f);
                }
            }
        } else if (beatRecord && s.announceRecord() && r.ordinal() >= Rarity.RARE.ordinal()) {
            Bukkit.broadcast(Component.text()
                    .append(Component.text("✦ Рекорд! ", Text.LAMP))
                    .append(Component.text(p.getName(), Text.CREAM))
                    .append(Component.text(" вытащил ", Text.MUTED))
                    .append(fish)
                    .append(Component.text(" на " + Fmt.kg(f.weight()) + " — тяжелее всех на сервере.", Text.MUTED))
                    .build());
        }
    }

    // ------------------------------------------------------------------ клады и прочее

    /** Сундучок «Арбузного везения»: монеты или пачка приманки. */
    public void maybeTreasure(Player p, RodData data) {
        Settings s = plugin.settings();
        double chance = s.treasureChance() + data.level(FishEnchant.MELON_LUCK) * 0.04;
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        if (rnd.nextDouble() >= chance) {
            return;
        }
        if (rnd.nextBoolean() && plugin.economy().ready()) {
            long coins = rnd.nextLong(s.treasureMin(), s.treasureMax() + 1L);
            if (plugin.economy().deposit(p, coins, "рыбалка: сундучок на крючке")) {
                p.sendMessage(Component.text()
                        .append(Component.text("✦ На крючке сундучок! ", Text.LAMP))
                        .append(Component.text("Внутри " + Text.coins(coins) + ".", Text.COIN))
                        .build());
                plugin.sound(p, Sound.BLOCK_CHEST_OPEN, 1.4f);
                return;
            }
        }
        Gear[] baits = {Gear.BAIT_WORM, Gear.BAIT_GRASSHOPPER, Gear.BAIT_FIREFLY, Gear.BAIT_MELON, Gear.BAIT_SHRIMP};
        Gear g = baits[rnd.nextInt(baits.length)];
        int n = rnd.nextInt(4, 13);
        give(p, GearItems.gear(g, n, plugin.models()));
        p.sendMessage(Component.text()
                .append(Component.text("✦ На крючке сундучок! ", Text.LAMP))
                .append(Component.text("Внутри: " + g.title() + " ×" + n + ".", Text.CREAM))
                .build());
        plugin.sound(p, Sound.BLOCK_CHEST_OPEN, 1.4f);
    }

    public static void give(Player p, ItemStack it) {
        Map<Integer, ItemStack> left = p.getInventory().addItem(it);
        for (ItemStack rest : left.values()) {
            p.getWorld().dropItemNaturally(p.getLocation(), rest);
        }
        if (!left.isEmpty()) {
            p.sendActionBar(Text.line("Инвентарь полон — улов упал под ноги", Text.LAMP));
        }
    }

    // ------------------------------------------------------------------ продажа

    public long unitPrice(Player p, CaughtFish f) {
        double trader = plugin.profile(p).bonus(Skill.TRADER);
        return Math.max(1, Math.round(f.price() * (1 + trader)));
    }

    public record Sale(int fish, long coins) {}

    /** Продать рыбу из указанных ячеек инвентаря (или всю рыбу, если slots == null). */
    public Sale sell(Player p, int[] slots) {
        if (!plugin.economy().ready()) {
            p.sendMessage(Text.line("Скупщик отошёл: экономика сервера не отвечает. Попробуй позже.", Text.BAD));
            return new Sale(0, 0);
        }
        ItemStack[] contents = p.getInventory().getStorageContents();
        int count = 0;
        long sum = 0;
        List<Integer> sold = new ArrayList<>();
        if (slots == null) {
            for (int i = 0; i < contents.length; i++) {
                sold.add(i);
            }
        } else {
            for (int i : slots) {
                sold.add(i);
            }
        }
        List<Integer> taken = new ArrayList<>();
        for (int i : sold) {
            if (i < 0 || i >= contents.length) {
                continue;
            }
            ItemStack it = contents[i];
            CaughtFish f = FishItems.read(it, plugin.catalog());
            if (f == null) {
                continue;
            }
            count += it.getAmount();
            sum += unitPrice(p, f) * it.getAmount();
            taken.add(i);
        }
        if (count == 0) {
            return new Sale(0, 0);
        }
        for (int i : taken) {
            p.getInventory().setItem(i, null);
        }
        if (!plugin.economy().deposit(p, sum, "рыбалка: продажа улова")) {
            // вернуть всё, как было
            for (int i : taken) {
                p.getInventory().setItem(i, contents[i]);
            }
            p.sendMessage(Text.line("Не получилось заплатить — рыба осталась у тебя.", Text.BAD));
            return new Sale(0, 0);
        }
        Profile prof = plugin.profile(p);
        prof.earned(prof.earned() + sum);
        plugin.storage().saveProfile(prof);
        plugin.storage().logSale(p.getUniqueId(), count, sum);
        CoreLink.stat(p.getUniqueId(), "fishing.earned", sum);
        return new Sale(count, sum);
    }
}
