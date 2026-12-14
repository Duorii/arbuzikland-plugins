package fun.arbuzikland.fishing.gui;

import fun.arbuzikland.fishing.ArbuzikFishing;
import fun.arbuzikland.fishing.skill.Profile;
import fun.arbuzikland.fishing.skill.Skill;
import fun.arbuzikland.fishing.util.Fmt;
import fun.arbuzikland.fishing.util.Text;
import net.kyori.adventure.text.Component;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/** Навыки: очко за каждый уровень рыбалки, до 10 в каждом навыке. Сброс — за монеты. */
public final class SkillsMenu extends Menu {

    static final int[] SLOTS = {20, 21, 22, 23, 24};
    private static final Icon[] ICONS = {Icon.SKILL_LUCK, Icon.SKILL_PATIENCE, Icon.SKILL_STRENGTH, Icon.SKILL_GIANT,
            Icon.SKILL_TRADER};

    private boolean confirmReset;

    public SkillsMenu(ArbuzikFishing plugin, Player viewer) {
        super(plugin, viewer);
    }

    @Override
    protected Background background() { return Background.SKILLS; }

    @Override
    protected String titleText() { return "Навыки рыбака"; }

    @Override
    protected void draw() {
        Profile prof = plugin.profile(viewer);
        int free = prof.freePoints();
        List<Component> head = new ArrayList<>(MainMenu.profileLore(plugin, prof));
        head.add(Component.empty());
        head.add(free > 0 ? Text.line("Свободных очков: " + free, Text.RIND)
                : Text.line("Новые очки — за новые уровни", Text.DIM));
        set(4, Items.head(viewer.getUniqueId(), viewer.getName(), Items.title(viewer.getName(), Text.LAMP), head));

        Skill[] all = Skill.values();
        for (int i = 0; i < all.length; i++) {
            Skill s = all[i];
            int lvl = prof.skill(s);
            List<Component> l = new ArrayList<>();
            l.add(Text.line(s.summary(), Text.CREAM));
            l.add(Text.line(s.perLevelText(), Text.MUTED));
            l.add(Component.empty());
            l.add(Text.line("■".repeat(lvl) + "□".repeat(Skill.MAX - lvl) + "  " + lvl + "/" + Skill.MAX,
                    lvl == Skill.MAX ? Text.LAMP : Text.RIND));
            l.add(Text.kv("Сейчас", Fmt.pct(lvl * s.perLevel()), Text.RIND));
            l.add(Component.empty());
            if (lvl >= Skill.MAX) {
                l.add(Text.line("Прокачано до предела", Text.LAMP));
            } else if (free > 0) {
                l.add(Text.hint("ЛКМ", "вложить очко"));
            } else {
                l.add(Text.line("Нет свободных очков", Text.DIM));
            }
            final Skill fs = s;
            set(SLOTS[i], Items.button(fancy, ICONS[i], Math.max(1, lvl), Items.title(s.title(), lvl > 0 ? Text.RIND : Text.CREAM), l),
                    t -> upgrade(fs));
        }

        set(45, Items.button(fancy, Icon.BACK, Items.title("Назад"), List.of()), t -> {
            click();
            go(new MainMenu(plugin, viewer));
        });
        long cost = plugin.settings().skillResetCost();
        List<Component> rl = new ArrayList<>();
        rl.add(Text.line("Вернуть все очки и раскидать заново.", Text.MUTED));
        rl.add(Text.kv("Цена", Text.coins(cost), Text.COIN));
        rl.add(Component.empty());
        rl.add(confirmReset ? Text.hint("ЛКМ ещё раз", "точно сбросить") : Text.hint("ЛКМ", "сбросить"));
        set(49, Items.button(fancy, Icon.RESET, Items.title(confirmReset ? "Точно сбросить?" : "Сбросить навыки",
                confirmReset ? Text.BAD : Text.CREAM), rl), t -> reset());
    }

    private void upgrade(Skill s) {
        Profile prof = plugin.profile(viewer);
        if (prof.freePoints() <= 0 || prof.skill(s) >= Skill.MAX) {
            error();
            return;
        }
        prof.skill(s, prof.skill(s) + 1);
        plugin.storage().saveProfile(prof);
        plugin.sound(viewer, Sound.ENTITY_PLAYER_LEVELUP, 1.8f);
        confirmReset = false;
        refresh();
    }

    private void reset() {
        Profile prof = plugin.profile(viewer);
        if (prof.spentPoints() == 0) {
            error();
            viewer.sendActionBar(Text.line("Сбрасывать нечего", Text.MUTED));
            return;
        }
        if (!confirmReset) {
            confirmReset = true;
            click();
            refresh();
            return;
        }
        long cost = plugin.settings().skillResetCost();
        if (cost > 0 && (!plugin.economy().ready() || !plugin.economy().withdraw(viewer, cost))) {
            error();
            viewer.sendActionBar(Text.line("Не хватает монет: нужно " + Text.coins(cost), Text.BAD));
            confirmReset = false;
            refresh();
            return;
        }
        prof.resetSkills();
        plugin.storage().saveProfile(prof);
        plugin.sound(viewer, Sound.BLOCK_GRINDSTONE_USE, 1.0f);
        viewer.sendActionBar(Text.line("Навыки сброшены. Очки свободны.", Text.RIND));
        confirmReset = false;
        refresh();
    }
}
