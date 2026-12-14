package fun.arbuzikland.fishing.gui;

import fun.arbuzikland.fishing.ArbuzikFishing;
import fun.arbuzikland.fishing.tournament.TournamentManager;
import fun.arbuzikland.fishing.util.Settings;
import fun.arbuzikland.fishing.util.Text;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/** Турнир: когда, как считаются очки, призы и текущая таблица. */
public final class TournamentMenu extends Menu {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    public TournamentMenu(ArbuzikFishing plugin, Player viewer) {
        super(plugin, viewer);
    }

    @Override
    protected Background background() { return Background.COLLECTION; }

    @Override
    protected String titleText() { return "Турнир рыбаков"; }

    @Override
    protected void draw() {
        TournamentManager t = plugin.tournament();
        Settings.Tournament cfg = plugin.settings().tournament();

        List<Component> info = new ArrayList<>(MainMenu.tournamentLore(plugin));
        info.remove(info.size() - 1);
        info.add(Component.empty());
        info.add(Text.line("Каждые " + cfg.everyHours() + " " + Text.plural(cfg.everyHours(), "час", "часа", "часов")
                + ", по " + cfg.durationMinutes() + " минут.", Text.MUTED));
        if (cfg.enabled()) {
            info.add(Text.kv("Ближайший", TIME.format(Instant.ofEpochMilli(t.running() ? t.endsAt() : t.nextStart())
                    .atZone(cfg.zone())) + (t.running() ? " (конец)" : ""), Text.CREAM));
        }
        set(0, Items.button(fancy, Icon.TOURNAMENT, Items.title("Турнир рыбаков", Text.LAMP), info));

        List<Component> prizes = new ArrayList<>();
        for (int i = 0; i < cfg.prizes().size(); i++) {
            prizes.add(Text.kv((i + 1) + "-е место", Text.coins(cfg.prizes().get(i)), Text.COIN));
        }
        if (cfg.participation() > 0) {
            prizes.add(Text.kv("За участие", "+" + Text.coins(cfg.participation()), Text.COIN));
        }
        prizes.add(Component.empty());
        prizes.add(Text.line("Участвует каждый, кто поймал хоть", Text.MUTED));
        prizes.add(Text.line("одну рыбу за время турнира.", Text.MUTED));
        set(8, Items.button(fancy, Icon.WALLET, Items.title("Призы", Text.COIN), prizes));

        if (t.running()) {
            List<TournamentManager.Score> rank = t.ranking();
            if (rank.isEmpty()) {
                set(22, Items.button(fancy, Icon.UNKNOWN, Items.title("Пока никто ничего не поймал", Text.MUTED),
                        List.of(Text.line("Самое время стать первым!", Text.CREAM))));
            }
            int[] slots = {19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34};
            for (int i = 0; i < Math.min(slots.length, rank.size()); i++) {
                TournamentManager.Score s = rank.get(i);
                boolean me = s.uuid.equals(viewer.getUniqueId());
                List<Component> l = new ArrayList<>();
                l.add(Text.kv("Очки", t.valueText(s), Text.CREAM));
                l.add(Text.kv("Рыб", Integer.toString(s.count), Text.MUTED));
                if (!s.biggestFish.isEmpty()) {
                    l.add(Text.kv("Лучшая", s.biggestFish, Text.MUTED));
                }
                set(slots[i], Items.head(s.uuid, s.name, Items.title((i + 1) + ". " + s.name,
                        i == 0 ? Text.LAMP : me ? Text.RIND : Text.CREAM), l));
            }
        } else {
            set(22, Items.button(fancy, Icon.HELP, Items.title("Как это работает"), List.of(
                    Text.line("Во время турнира ловится обычная рыба,", Text.CREAM),
                    Text.line("а её вес идёт в общий зачёт.", Text.CREAM),
                    Text.line("Сверху появится полоска с твоим местом.", Text.MUTED),
                    Text.line("Побеждает " + t.mode().title() + ".", Text.MUTED))));
        }

        set(45, Items.button(fancy, Icon.BACK, Items.title("В меню"), List.of()), t2 -> {
            click();
            go(new MainMenu(plugin, viewer));
        });
    }
}
