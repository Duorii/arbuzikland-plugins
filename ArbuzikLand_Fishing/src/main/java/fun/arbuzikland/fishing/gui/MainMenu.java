package fun.arbuzikland.fishing.gui;

import fun.arbuzikland.fishing.ArbuzikFishing;
import fun.arbuzikland.fishing.fish.FishingService;
import fun.arbuzikland.fishing.rod.RodData;
import fun.arbuzikland.fishing.skill.Levels;
import fun.arbuzikland.fishing.skill.Profile;
import fun.arbuzikland.fishing.tournament.TournamentManager;
import fun.arbuzikland.fishing.util.Fmt;
import fun.arbuzikland.fishing.util.Text;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/** Главное окно /рыбалка: профиль и все разделы. */
public final class MainMenu extends Menu {

    public MainMenu(ArbuzikFishing plugin, Player viewer) {
        super(plugin, viewer);
    }

    @Override
    protected Background background() { return Background.MAIN; }

    @Override
    protected String titleText() { return "Рыбалка"; }

    @Override
    protected void draw() {
        Profile prof = plugin.profile(viewer);
        set(13, Items.head(viewer.getUniqueId(), viewer.getName(), Items.title(viewer.getName(), Text.LAMP),
                profileLore(plugin, prof)));

        set(19, Items.button(fancy, Icon.ROD, Items.title("Удочка"), List.of(
                Text.line("Поплавок, леска, крючок, приманка", Text.MUTED),
                Text.line("и рыбацкие зачарования.", Text.MUTED),
                Component.empty(),
                Text.hint("ЛКМ", "открыть (удочка в руке)"),
                Text.hint("Shift + ЛКМ удочкой", "то же самое прямо у воды"))), t -> {
            if (!RodData.isRod(viewer.getInventory().getItemInMainHand())) {
                error();
                viewer.sendActionBar(Text.line("Возьми удочку в руку", Text.BAD));
                return;
            }
            click();
            go(new RodMenu(plugin, viewer));
        });
        set(21, Items.button(fancy, Icon.SHOP, Items.title("Лавка рыбака"), List.of(
                Text.line("Поплавки, лески, крючки и приманка.", Text.MUTED),
                Component.empty(),
                Text.hint("ЛКМ", "открыть"))), t -> {
            click();
            go(new ShopMenu(plugin, viewer));
        });
        set(23, Items.button(fancy, Icon.SELL, Items.title("Скупщик"), List.of(
                Text.line("Продай улов за монеты. Чем тяжелее", Text.MUTED),
                Text.line("рыба, тем дороже.", Text.MUTED),
                Component.empty(),
                Text.hint("ЛКМ", "открыть"))), t -> {
            click();
            go(new SellMenu(plugin, viewer));
        });
        int free = prof.freePoints();
        set(25, Items.button(fancy, Icon.SKILLS, Math.max(1, free), Items.title("Навыки"), List.of(
                Text.line("Удача, терпение, сила, великан, торговец.", Text.MUTED),
                Component.empty(),
                free > 0 ? Text.line("Свободных очков: " + free, Text.RIND) : Text.line("Свободных очков нет", Text.DIM),
                Text.hint("ЛКМ", "открыть"))), t -> {
            click();
            go(new SkillsMenu(plugin, viewer));
        });

        int got = FishingService.collected(prof);
        set(37, Items.button(fancy, Icon.COLLECTION, Items.title("Коллекция"), List.of(
                Text.line("Все виды рыбы по водоёмам.", Text.MUTED),
                Text.kv("Собрано", got + " из " + plugin.catalog().size(), Text.RIND),
                Component.empty(),
                Text.hint("ЛКМ", "открыть"))), t -> {
            click();
            go(new CollectionMenu(plugin, viewer, 0));
        });
        set(39, Items.button(fancy, Icon.RECORDS, Items.title("Рекорды"), List.of(
                Text.line("Лучшие рыбаки сервера.", Text.MUTED),
                Component.empty(),
                Text.hint("ЛКМ", "открыть"))), t -> {
            click();
            go(new RecordsMenu(plugin, viewer));
        });
        set(41, Items.button(fancy, Icon.TOURNAMENT, Items.title("Турнир"), tournamentLore(plugin)), t -> {
            click();
            go(new TournamentMenu(plugin, viewer));
        });
        set(43, Items.button(fancy, Icon.HELP, Items.title("Как ловить"), helpLore()));
        set(49, Items.button(fancy, Icon.CLOSE, Items.title("Закрыть"), List.of()), t -> {
            click();
            close();
        });
    }

    static List<Component> profileLore(ArbuzikFishing plugin, Profile prof) {
        List<Component> l = new ArrayList<>();
        long[] pr = Levels.progress(prof.xp());
        l.add(Text.kv("Уровень рыбалки", Integer.toString(prof.level()), Text.RIND));
        l.add(Text.line(bar(pr[0], pr[1]) + "  " + Text.num(pr[0]) + " / " + Text.num(pr[1]), Text.MUTED));
        l.add(Component.empty());
        l.add(Text.kv("Поймано рыбы", Text.num(prof.caught()), Text.CREAM));
        l.add(Text.kv("Общий вес", Fmt.kg(prof.totalWeight()), Text.CREAM));
        l.add(Text.kv("Легендарных", Integer.toString(prof.legendaries()), Text.LAMP));
        l.add(Text.kv("Побед в турнирах", Integer.toString(prof.tournamentWins()), Text.LAMP));
        l.add(Text.kv("Заработано", Text.coins(prof.earned()), Text.COIN));
        return l;
    }

    static String bar(long have, long need) {
        int n = 20;
        int f = need <= 0 ? n : (int) Math.min(n, have * n / need);
        return "■".repeat(f) + "□".repeat(n - f);
    }

    static List<Component> tournamentLore(ArbuzikFishing plugin) {
        TournamentManager t = plugin.tournament();
        List<Component> l = new ArrayList<>();
        if (t.running()) {
            long left = (t.endsAt() - System.currentTimeMillis()) / 1000;
            l.add(Text.line("Идёт прямо сейчас!", Text.RIND));
            l.add(Text.kv("Осталось", Fmt.clock(left), Text.CREAM));
        } else if (plugin.settings().tournament().enabled()) {
            l.add(Text.kv("Следующий через", Text.left(t.nextStart() - System.currentTimeMillis()), Text.CREAM));
        } else {
            l.add(Text.line("Турниры выключены", Text.DIM));
        }
        l.add(Text.kv("Побеждает", t.mode().title(), Text.MUTED));
        l.add(Component.empty());
        l.add(Text.hint("ЛКМ", "таблица и призы"));
        return l;
    }

    static List<Component> helpLore() {
        return List.of(
                Text.line("1. Закинь удочку (ПКМ) и жди поклёвку.", Text.CREAM),
                Text.line("2. «Клюёт!» — жми ПКМ, начнётся подсечка.", Text.CREAM),
                Text.line("3. Держи ПКМ, чтобы зелёная зона шла вверх,", Text.CREAM),
                Text.line("   отпускай — она падает. Держи рыбу в зоне,", Text.CREAM),
                Text.line("   пока шкала улова сверху не заполнится.", Text.CREAM),
                Component.empty(),
                Text.line("В каждом водоёме своя рыба: река, озеро,", Text.MUTED),
                Text.line("болото, моря, джунгли, пещеры и другие.", Text.MUTED),
                Text.line("Некоторые клюют только ночью или в дождь.", Text.MUTED),
                Component.empty(),
                Text.line("Червяки находятся, когда копаешь траву.", Text.MUTED),
                Text.line("Рыбацкие книги — в сундуках данжей.", Text.MUTED));
    }
}
