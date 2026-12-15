package fun.arbuzikland.menu.gui;

import fun.arbuzikland.menu.ArbuzikMenu;
import fun.arbuzikland.menu.util.Text;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Material;
import org.bukkit.Statistic;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * Статистика сезона из ванильной статистики игрока (она живёт в мире, поэтому обнуляется с вайпом).
 * Восемь плиток: время, путь, мобы, игроки, смерти, рыба, торговля, разведение.
 */
public final class StatsMenu extends ButtonMenu {

    private static final Statistic[] MOVES = {
            Statistic.WALK_ONE_CM, Statistic.SPRINT_ONE_CM, Statistic.CROUCH_ONE_CM, Statistic.SWIM_ONE_CM,
            Statistic.WALK_ON_WATER_ONE_CM, Statistic.WALK_UNDER_WATER_ONE_CM, Statistic.CLIMB_ONE_CM,
            Statistic.AVIATE_ONE_CM, Statistic.BOAT_ONE_CM, Statistic.HORSE_ONE_CM, Statistic.MINECART_ONE_CM,
            Statistic.PIG_ONE_CM, Statistic.STRIDER_ONE_CM, Statistic.FLY_ONE_CM
    };

    public StatsMenu(ArbuzikMenu plugin, Player viewer) {
        super(plugin, viewer);
    }

    @Override
    protected Background background() {
        return Background.STATS;
    }

    @Override
    protected String titleText() {
        return plugin.settings().titleStats();
    }

    @Override
    protected void draw() {
        Player p = viewer;
        long played = p.getStatistic(Statistic.PLAY_ONE_MINUTE) / 20L;
        long moved = 0;
        for (Statistic s : MOVES) {
            moved += p.getStatistic(s);
        }
        long mobs = p.getStatistic(Statistic.MOB_KILLS);
        long players = p.getStatistic(Statistic.PLAYER_KILLS);
        long deaths = p.getStatistic(Statistic.DEATHS);
        long sinceDeath = p.getStatistic(Statistic.TIME_SINCE_DEATH) / 20L;
        long fish = p.getStatistic(Statistic.FISH_CAUGHT);
        long trades = p.getStatistic(Statistic.TRADED_WITH_VILLAGER);
        long bred = p.getStatistic(Statistic.ANIMALS_BRED);

        List<Component> head = new ArrayList<>();
        head.add(Text.kv("Ранг", plugin.hooks().rankName(p), Text.CREAM));
        head.add(Text.kv("Сейчас на сервере", String.valueOf(org.bukkit.Bukkit.getOnlinePlayers().size()), Text.RIND));
        head.add(Component.empty());
        head.add(Text.line("Статистика обнуляется с вайпом —", Text.DIM));
        head.add(Text.line("каждый сезон начинаем вместе!", Text.DIM));
        set(4, Items.head(fancy, p, Text.line(p.getName(), Text.LAMP), head), null);

        tile(19, "stat_time", Material.CLOCK, "Время в игре", Text.duration(played), Text.LAMP,
                played >= 36_000 ? "Настоящий житель Арбузика!" : "Каждая минута — сочная.");
        tile(21, "stat_distance", Material.LEATHER_BOOTS, "Пройдено", Text.distance(moved), Text.RIND,
                "Пешком, вплавь, верхом и на элитрах.");
        tile(23, "stat_mobs", Material.ZOMBIE_HEAD, "Мобов побеждено", Text.num(mobs), Text.BAD,
                mobs == 0 ? "Мирный арбуз — тоже путь." : "Ночью без тебя было бы страшнее.");
        tile(25, "stat_players", Material.IRON_SWORD, "Побед в PvP", Text.num(players), TextColor.color(0x7FC8FF),
                "Только честные бои с включённым PvP.");
        tile(37, "stat_deaths", Material.SKELETON_SKULL, "Смертей", Text.num(deaths), Text.MUTED,
                deaths == 0 ? "Ни разу! Береги себя и дальше." : "Без смерти: " + Text.duration(sinceDeath));
        tile(39, "stat_fish", Material.COD, "Рыбы поймано", Text.num(fish), TextColor.color(0x7FC8FF),
                "Загляни в /рыбалка — там рекорды.");
        tile(41, "stat_trades", Material.EMERALD, "Сделок с жителями", Text.num(trades), Text.RIND,
                "Изумруды любят счёт.");
        tile(43, "stat_bred", Material.WHEAT, "Животных выращено", Text.num(bred), TextColor.color(0xFF7A8C),
                "Фермер года, не иначе.");
        backButton();
    }

    private void tile(int slot, String icon, Material fallback, String name, String value, TextColor color, String note) {
        List<Component> lore = List.of(
                Text.separator(),
                Text.line(value, color),
                Component.empty(),
                Text.line(note, Text.MUTED));
        set(slot, Items.button(fancy, icon, fallback, Text.line(name, Text.CREAM), lore), null);
    }
}
