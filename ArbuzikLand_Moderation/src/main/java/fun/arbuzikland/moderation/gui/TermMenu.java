package fun.arbuzikland.moderation.gui;

import fun.arbuzikland.moderation.ArbuzikModeration;
import fun.arbuzikland.moderation.config.Rule;
import fun.arbuzikland.moderation.config.Settings;
import fun.arbuzikland.moderation.config.StaffRole;
import fun.arbuzikland.moderation.util.Durations;
import fun.arbuzikland.moderation.util.Text;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Второй шаг: срок. Сверху — игрок (11), пункт правил (13) и сколько раз уже нарушал (15);
 * посередине — лестница сроков из конфига (ряд 28–34), нужный по истории срок подсвечен;
 * 40 — заметка/доказательства; низ: 45 назад, 49 выдать, 53 закрыть.
 */
public final class TermMenu extends Menu {

    /** Сроки, для которых в моде нарисованы кнопки; остальные — общая кнопка с часами. */
    static final Set<String> DRAWN = Set.of("15m", "30m", "1h", "2h", "3h", "6h", "12h", "1d", "2d", "3d", "5d", "7d",
            "14d", "30d", "60d", "90d", "perm");

    private final PunishDraft draft;

    public TermMenu(ArbuzikModeration plugin, Player viewer, PunishDraft draft) {
        super(plugin, viewer);
        this.draft = draft;
    }

    @Override
    protected Background background() {
        return Background.TERM;
    }

    @Override
    protected Component titleText() {
        return Component.text(draft.type.title() + " · ", Text.CREAM).append(Component.text(draft.target.name(), Text.LAMP));
    }

    @Override
    protected void draw() {
        Rule rule = draft.rule;
        StaffRole role = plugin.settings().role(viewer);
        int count = draft.count(rule);
        if (draft.term == null) {
            draft.term = pickDefault(rule, role, count);
        }

        set(11, Items.head(Bukkit.getOfflinePlayer(draft.target.id()), fancy, Items.title(draft.target.name(), Text.LAMP), List.of(
                Text.kv("Сейчас", draft.target.online() != null ? "в сети" : "не в сети",
                        draft.target.online() != null ? Text.RIND : Text.MUTED),
                Text.kv("Наказаний всего", Integer.toString(draft.history.size()), Text.CREAM))));

        List<Component> card = new ArrayList<>();
        for (String line : RulesMenu.wrap(rule.description(), 38)) {
            card.add(Text.line(line, Text.MUTED));
        }
        card.add(Component.empty());
        card.add(Text.kv("Сроки", RulesMenu.ladder(rule), Text.CREAM));
        set(13, Items.button(fancy, "rule_" + rule.icon(), RulesMenu.fallback(rule.icon()), Items.title(rule.label(), Text.CREAM), card),
                t -> {
                    click();
                    go(new RulesMenu(plugin, viewer, draft));
                });

        var times = Items.button(fancy, count == 0 ? "first_time" : "repeat", Material.BOOK,
                Items.title(count == 0 ? "Первое нарушение" : (count + 1) + "-е нарушение по пункту", count == 0 ? Text.RIND : Text.LAMP),
                List.of(Text.line(count == 0 ? "Подсвечен первый срок из лестницы." : "Подсвечен срок по лестнице: чем чаще — тем строже.",
                        Text.MUTED)));
        if (count > 0) {
            Items.counted(times, count + 1);
        }
        set(15, times);

        List<Long> terms = rule.terms();
        int n = Math.min(7, terms.size());
        int start = 31 - n / 2;
        long suggested = rule.suggested(count);
        for (int i = 0; i < n; i++) {
            long term = terms.get(i);
            boolean ok = Settings.allowed(role, draft.type, term);
            boolean selected = draft.term != null && draft.term == term;
            boolean recommended = term == suggested;
            String code = Durations.code(term);
            String model = !ok ? "term_lock" : "term_" + (DRAWN.contains(code) ? code : "other") + (selected ? "_sel" : "");
            List<Component> lore = new ArrayList<>();
            if (recommended) {
                lore.add(Text.line("★ подходит по истории игрока", Text.LAMP));
            }
            if (!ok) {
                lore.add(Text.line("Дольше, чем можно роли " + (role == null ? "?" : role.name()) + ".", Text.BAD));
            } else {
                lore.add(Text.hint("ЛКМ", selected ? "выбрано" : "выбрать"));
            }
            var it = Items.button(fancy, model, !ok ? Material.GRAY_DYE : selected ? Material.LIME_DYE : Material.CLOCK,
                    Items.title(Durations.human(term), !ok ? Text.DIM : selected ? Text.RIND : Text.CREAM), lore);
            if (selected) {
                Items.glow(it);
            }
            set(start + i, it, t -> {
                if (!ok) {
                    error();
                    return;
                }
                click();
                draft.term = term;
                refresh();
            });
        }

        boolean hasNote = draft.note != null && !draft.note.isBlank();
        set(40, Items.button(fancy, hasNote ? "note_done" : "note", Material.WRITABLE_BOOK,
                Items.title(hasNote ? "Заметка добавлена" : "Добавить заметку", hasNote ? Text.RIND : Text.CREAM), List.of(
                        hasNote ? Text.line("«" + cut(draft.note) + "»", Text.CREAM)
                                : Text.line("Ссылка на скрин, координаты гриф-места…", Text.MUTED),
                        Text.line("Видит только персонал в истории.", Text.DIM),
                        Component.empty(),
                        Text.hint("ЛКМ", hasNote ? "изменить" : "написать"))), t -> {
            click();
            Dialogs.text(plugin, viewer, "Заметка к наказанию", "Доказательства и подробности для других модераторов.",
                    draft.note, text -> {
                        draft.note = text.isBlank() ? null : text;
                        new TermMenu(plugin, viewer, draft).open();
                    }, () -> new TermMenu(plugin, viewer, draft).open());
        });

        set(45, Items.button(fancy, "back", Material.ARROW, Items.title("К пунктам правил"), List.of()), t -> {
            click();
            go(new RulesMenu(plugin, viewer, draft));
        });

        boolean ready = draft.term != null && Settings.allowed(role, draft.type, draft.term);
        List<Component> confirm = new ArrayList<>();
        confirm.add(Text.kv("Кому", draft.target.name(), Text.LAMP));
        confirm.add(Text.kv("Что", draft.type.title() + (draft.term == null ? "" : " на " + Durations.human(draft.term)), Text.CREAM));
        confirm.add(Text.kv("За что", rule.label(), Text.CREAM));
        confirm.add(Component.empty());
        confirm.add(ready ? Text.hint("ЛКМ", "выдать") : Text.line("Выбери доступный срок.", Text.BAD));
        set(49, Items.button(fancy, ready ? "confirm" : "confirm_off", ready ? Material.LIME_CONCRETE : Material.GRAY_CONCRETE,
                Items.title(ready ? "Выдать " + draft.type.word() : "Срок не выбран", ready ? Text.RIND : Text.DIM), confirm), t -> {
            if (!ready) {
                error();
                return;
            }
            String err = plugin.punish().deny(viewer, draft.target, draft.type, draft.term);
            if (err != null) {
                error();
                plugin.send(viewer, "<#FF6B6B>" + Text.escape(err));
                return;
            }
            plugin.punish().punish(viewer, draft.target, draft.type, rule, null, draft.term, draft.note);
            plugin.sound(viewer, Sound.BLOCK_ANVIL_LAND, 1.6f);
            close();
        });

        set(53, Items.button(fancy, "close", Material.BARRIER, Items.title("Закрыть без наказания"), List.of()), t -> {
            click();
            close();
        });
    }

    /** Срок по истории; если роли нельзя — самый долгий из разрешённых. */
    private Long pickDefault(Rule rule, StaffRole role, int count) {
        long suggested = rule.suggested(count);
        if (Settings.allowed(role, draft.type, suggested)) {
            return suggested;
        }
        Long best = null;
        for (long t : rule.terms()) {
            if (Settings.allowed(role, draft.type, t)) {
                best = t;
            }
        }
        return best;
    }

    private static String cut(String s) {
        return s.length() > 36 ? s.substring(0, 35) + "…" : s;
    }
}
