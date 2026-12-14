package fun.arbuzikland.fishing.gui;

import fun.arbuzikland.fishing.ArbuzikFishing;
import fun.arbuzikland.fishing.fish.FishingService;
import fun.arbuzikland.fishing.model.CollectionEntry;
import fun.arbuzikland.fishing.model.FishRecord;
import fun.arbuzikland.fishing.model.FishType;
import fun.arbuzikland.fishing.model.Water;
import fun.arbuzikland.fishing.skill.Profile;
import fun.arbuzikland.fishing.util.Art;
import fun.arbuzikland.fishing.util.Fmt;
import fun.arbuzikland.fishing.util.Text;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Коллекция: строка — водоём, в ней его рыбы. Неизвестные видны силуэтом. */
public final class CollectionMenu extends Menu {

    private static final int PER_PAGE = 5;
    private final int page;

    public CollectionMenu(ArbuzikFishing plugin, Player viewer, int page) {
        super(plugin, viewer);
        this.page = page;
    }

    @Override
    protected Background background() { return Background.COLLECTION; }

    @Override
    protected String titleText() { return "Коллекция · " + (page + 1) + "/" + pages(); }

    private static int pages() {
        return (Water.values().length + PER_PAGE - 1) / PER_PAGE;
    }

    @Override
    protected void draw() {
        Profile prof = plugin.profile(viewer);
        Water[] waters = Water.values();
        for (int row = 0; row < PER_PAGE; row++) {
            int wi = page * PER_PAGE + row;
            if (wi >= waters.length) {
                break;
            }
            Water w = waters[wi];
            List<FishType> fish = plugin.catalog().in(w);
            int got = 0;
            for (FishType f : fish) {
                if (prof.collection().containsKey(f.id())) {
                    got++;
                }
            }
            set(row * 9, Items.button(fancy, Art.ui("water_" + w.key()), w.icon(), 1, Items.title(w.title(), w.color()), List.of(
                    Text.kv("Поймано видов", got + " из " + fish.size(), got == fish.size() ? Text.LAMP : Text.CREAM),
                    Text.line(whereText(w), Text.DIM))));
            for (int i = 0; i < Math.min(7, fish.size()); i++) {
                set(row * 9 + 1 + i, fishIcon(fish.get(i), prof.collection().get(fish.get(i).id())));
            }
            if (got == fish.size() && !fish.isEmpty()) {
                set(row * 9 + 8, Items.button(fancy, Icon.TROPHY, Items.title("Водоём собран!", Text.LAMP),
                        List.of(Text.line("Все рыбы «" + w.title() + "» в коллекции.", Text.MUTED))));
            }
        }

        int total = plugin.catalog().size();
        int got = FishingService.collected(prof);
        set(45, page > 0
                ? Items.button(fancy, Icon.PREV, Items.title("Назад"), List.of())
                : Items.button(fancy, Icon.BACK, Items.title("В меню"), List.of()), t -> {
            click();
            go(page > 0 ? new CollectionMenu(plugin, viewer, page - 1) : new MainMenu(plugin, viewer));
        });
        set(49, Items.button(fancy, Icon.COLLECTION, Items.title("Коллекция"), List.of(
                Text.kv("Собрано", got + " из " + total, Text.RIND),
                Text.line(MainMenu.bar(got, total), Text.MUTED))));
        if (page < pages() - 1) {
            set(53, Items.button(fancy, Icon.NEXT, Items.title("Дальше"), List.of()), t -> {
                click();
                go(new CollectionMenu(plugin, viewer, page + 1));
            });
        }
    }

    private static String whereText(Water w) {
        return switch (w) {
            case RIVER -> "Реки, в том числе замёрзшие";
            case LAKE -> "Озёра и пруды равнин и лесов";
            case SWAMP -> "Болота, мангры, бледный сад";
            case OCEAN -> "Обычный океан и пляжи";
            case WARM -> "Тёплые и умеренные океаны";
            case COLD -> "Холодные океаны и снежные края";
            case DEEP -> "Глубокий и глубокий умеренный океан";
            case JUNGLE -> "Джунгли и бамбуковые леса";
            case CAVE -> "Под землёй: пышные и карстовые пещеры";
            case CHERRY -> "Вишнёвые рощи, цветочные леса, луга";
            case MUSHROOM -> "Грибные острова";
        };
    }

    private ItemStack fishIcon(FishType f, CollectionEntry e) {
        List<Component> l = new ArrayList<>();
        l.add(Text.line(f.rarity().stars() + " " + f.rarity().title(), f.rarity().color()));
        if (!f.when().hint().isEmpty()) {
            l.add(Text.line("☾ " + f.when().hint(), Text.LAMP));
        }
        FishRecord rec = plugin.records().get(f.id());
        if (e == null) {
            l.add(Text.line("Ещё не поймана", Text.DIM));
            if (rec != null) {
                l.add(Text.kv("Рекорд сервера", Fmt.kg(rec.weight()) + " — " + rec.name(), Text.MUTED));
            }
            return Items.button(fancy, new NamespacedKey(Art.NS, "fishing/fish/" + f.id() + "_unknown"), Material.GRAY_DYE, 1,
                    Items.title("???", Text.DIM), l);
        }
        if (!f.description().isEmpty()) {
            l.add(Component.text(f.description(), Text.DIM).decoration(TextDecoration.ITALIC, true));
        }
        l.add(Component.empty());
        l.add(Text.kv("Поймано", e.count + " шт.", Text.CREAM));
        l.add(Text.kv("Твоя лучшая", Fmt.kg(e.bestWeight) + ", " + Fmt.cm(e.bestLength), Text.CREAM));
        l.add(Text.kv("Бывает", Fmt.cm(f.minLength()) + " – " + Fmt.cm(f.maxLength()), Text.MUTED));
        if (rec != null) {
            boolean mine = rec.uuid().equals(viewer.getUniqueId());
            l.add(Text.kv("Рекорд сервера", Fmt.kg(rec.weight()) + " — " + (mine ? "твой!" : rec.name()),
                    mine ? Text.LAMP : Text.MUTED));
        }
        ItemStack it = Items.button(fancy, Art.fish(f.id()), f.fallback(), Math.max(1, Math.min(99, e.count)),
                Items.title(f.name(), f.rarity().color()), l);
        if (it != null && fancy) {
            it.editMeta(m -> m.setTooltipStyle(Art.tooltip(f.rarity())));
        }
        return it;
    }
}
