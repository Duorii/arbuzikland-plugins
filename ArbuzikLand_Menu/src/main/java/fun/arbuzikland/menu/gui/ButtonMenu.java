package fun.arbuzikland.menu.gui;

import fun.arbuzikland.menu.ArbuzikMenu;
import fun.arbuzikland.menu.util.Settings.Action;
import fun.arbuzikland.menu.util.Settings.Button;
import fun.arbuzikland.menu.util.Text;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.List;

/** Окно с кнопками из config.yml: подстановки, подсказки мыши, «Скоро» для отсутствующих плагинов. */
public abstract class ButtonMenu extends Menu {

    protected ButtonMenu(ArbuzikMenu plugin, Player viewer) {
        super(plugin, viewer);
    }

    /** Подстановки &lt;player&gt; &lt;coins&gt; &lt;slices&gt; &lt;online&gt; &lt;rank&gt; — считаются один раз на отрисовку. */
    protected TagResolver placeholders() {
        long coins = plugin.hooks().coins(viewer);
        long slices = plugin.hooks().slices(viewer);
        String rankColor = plugin.hooks().rankColor(viewer);
        Component rank = Component.text(plugin.hooks().rankName(viewer),
                rankColor != null ? TextColor.fromHexString(rankColor) : Text.CREAM);
        return TagResolver.resolver(
                Placeholder.unparsed("player", viewer.getName()),
                Placeholder.unparsed("coins", coins < 0 ? "—" : Text.num(coins) + " " + Text.plural(coins, "монета", "монеты", "монет")),
                Placeholder.unparsed("slices", slices < 0 ? "—" : Text.num(slices) + " " + Text.plural(slices, "ломтик", "ломтика", "ломтиков")),
                Placeholder.unparsed("online", String.valueOf(Bukkit.getOnlinePlayers().size())),
                Placeholder.component("rank", rank));
    }

    protected void drawButtons(List<Button> buttons, TagResolver tags) {
        for (Button b : buttons) {
            if (b.permission() != null && !viewer.hasPermission(b.permission())) {
                continue;
            }
            boolean ready = available(b);
            List<Component> lore = new ArrayList<>();
            for (String line : b.lore()) {
                lore.add(Text.mm(line, tags));
            }
            lore.add(Component.empty());
            if (!ready) {
                lore.add(Text.line("🍉 Скоро на сервере!", Text.LAMP));
                set(b.slot(), Items.button(fancy, "soon", Material.GRAY_DYE, Text.mm(b.name(), tags).color(Text.DIM), lore),
                        t -> plugin.soon(viewer));
                continue;
            }
            lore.add(Text.hint("ЛКМ", b.hint().isBlank() ? "открыть" : b.hint()));
            if (b.right() != null) {
                lore.add(Text.hint("ПКМ", b.rightHint().isBlank() ? "второе действие" : b.rightHint()));
            }
            set(b.slot(), Items.button(fancy, b.icon(), b.material(), Text.mm(b.name(), tags), lore), t -> {
                Action a = t.isRightClick() && b.right() != null ? b.right() : b.left();
                plugin.run(viewer, a);
            });
        }
    }

    private static boolean available(Button b) {
        if (b.requiresPlugin() == null) {
            return true;
        }
        Plugin p = Bukkit.getPluginManager().getPlugin(b.requiresPlugin());
        return p != null && p.isEnabled();
    }

    /** Кнопка «Назад» в нижнем ряду. */
    protected void backButton() {
        set(49, Items.button(fancy, "back", Material.ARROW, Text.line("Назад", Text.CREAM),
                        List.of(Text.line("В главное меню", Text.MUTED), Component.empty(), Text.hint("ЛКМ", "вернуться"))),
                t -> plugin.open(viewer, "main"));
    }
}
