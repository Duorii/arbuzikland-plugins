package fun.arbuzikland.fishing.gui;

import fun.arbuzikland.fishing.ArbuzikFishing;
import fun.arbuzikland.fishing.skill.Profile;
import fun.arbuzikland.fishing.util.Fmt;
import fun.arbuzikland.fishing.util.Text;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;
import java.util.function.ToDoubleFunction;

/** Рекорды: четыре таблицы по 8 мест — уровень, улов, общий вес, победы в турнирах. */
public final class RecordsMenu extends Menu {

    public RecordsMenu(ArbuzikFishing plugin, Player viewer) {
        super(plugin, viewer);
    }

    @Override
    protected Background background() { return Background.COLLECTION; }

    @Override
    protected String titleText() { return "Рекорды"; }

    @Override
    protected void draw() {
        row(0, Icon.TOP_LEVEL, "Лучшие рыбаки", "по уровню и опыту", p -> (double) p.xp(),
                p -> "уровень " + p.level());
        row(1, Icon.TOP_CAUGHT, "Больше всех поймали", "штук рыбы за всё время", p -> (double) p.caught(),
                p -> Text.num(p.caught()) + " " + Text.plural(p.caught(), "рыба", "рыбы", "рыб"));
        row(2, Icon.TOP_WEIGHT, "Самый тяжёлый улов", "общий вес всей рыбы", Profile::totalWeight,
                p -> Fmt.kg(p.totalWeight()));
        row(3, Icon.TOP_WINS, "Чемпионы турниров", "побед в турнирах", p -> (double) p.tournamentWins(),
                p -> p.tournamentWins() + " " + Text.plural(p.tournamentWins(), "победа", "победы", "побед"));
        row(4, Icon.TROPHY, "Легендарные рыбаки", "поймано легендарных рыб", p -> (double) p.legendaries(),
                p -> p.legendaries() + " " + Text.plural(p.legendaries(), "легенда", "легенды", "легенд"));

        set(45, Items.button(fancy, Icon.BACK, Items.title("В меню"), List.of()), t -> {
            click();
            go(new MainMenu(plugin, viewer));
        });
    }

    private void row(int row, Icon icon, String title, String what, ToDoubleFunction<Profile> key,
                     Function<Profile, String> text) {
        List<Profile> all = new ArrayList<>();
        for (Profile p : plugin.profiles().values()) {
            if (key.applyAsDouble(p) > 0) {
                all.add(p);
            }
        }
        all.sort(Comparator.comparingDouble(key).reversed());
        int mine = -1;
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).uuid().equals(viewer.getUniqueId())) {
                mine = i + 1;
                break;
            }
        }
        List<Component> lore = new ArrayList<>();
        lore.add(Text.line(what, Text.MUTED));
        lore.add(Component.empty());
        lore.add(mine > 0 ? Text.kv("Твоё место", Integer.toString(mine), Text.RIND)
                : Text.line("Тебя пока нет в таблице", Text.DIM));
        set(row * 9, Items.button(fancy, icon, Items.title(title, Text.LAMP), lore));
        for (int i = 0; i < Math.min(8, all.size()); i++) {
            Profile p = all.get(i);
            boolean me = p.uuid().equals(viewer.getUniqueId());
            set(row * 9 + 1 + i, Items.head(p.uuid(), p.name(),
                    Items.title((i + 1) + ". " + p.name(), i == 0 ? Text.LAMP : me ? Text.RIND : Text.CREAM),
                    List.of(Text.line(text.apply(p), Text.CREAM))));
        }
    }
}
