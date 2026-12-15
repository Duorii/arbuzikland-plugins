package fun.arbuzikland.moderation.gui;

import fun.arbuzikland.moderation.ArbuzikModeration;
import fun.arbuzikland.moderation.config.PunishType;
import fun.arbuzikland.moderation.config.Rule;
import fun.arbuzikland.moderation.config.Settings;
import fun.arbuzikland.moderation.config.StaffRole;
import fun.arbuzikland.moderation.model.Punishment;
import fun.arbuzikland.moderation.service.PunishService;
import fun.arbuzikland.moderation.util.Durations;
import fun.arbuzikland.moderation.util.Text;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * Первый шаг /ban и /mute: выбрать пункт правил. Пункты стоят в середине окна (до 28 штук),
 * у каждого — значок, описание, лестница сроков и сколько раз игрок уже нарушал этот пункт.
 * Низ: 45 закрыть, 47 бан ⇄ мут, 49 игрок, 51 история, 53 кик.
 */
public final class RulesMenu extends Menu {

    /** Места под пункты: ряды 2–5, без крайних столбцов. */
    static final int[] SLOTS = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24, 25,
            28, 29, 30, 31, 32, 33, 34, 37, 38, 39, 40, 41, 42, 43};

    private final PunishDraft draft;

    public RulesMenu(ArbuzikModeration plugin, Player viewer, PunishDraft draft) {
        super(plugin, viewer);
        this.draft = draft;
    }

    /** Загрузить историю игрока и открыть меню (если пункт уже выбран — сразу выбор срока). */
    public static void open(ArbuzikModeration plugin, Player staff, PunishService.Target target, PunishType type, Rule preset) {
        plugin.storage().ruleCounts(target.id()).thenCombine(plugin.storage().history(target.id(), 30), (counts, history) ->
                new PunishDraft(target, type, counts, history)).whenComplete((draft, err) -> Bukkit.getScheduler().runTask(plugin, () -> {
            if (!staff.isOnline()) {
                return;
            }
            if (err != null || draft == null) {
                plugin.send(staff, "<#FF6B6B>Не получилось прочитать историю игрока: " + (err == null ? "?" : Text.escape(String.valueOf(err.getMessage()))));
                return;
            }
            if (preset != null) {
                draft.rule = preset;
                new TermMenu(plugin, staff, draft).open();
            } else {
                new RulesMenu(plugin, staff, draft).open();
            }
        }));
    }

    @Override
    protected Background background() {
        return Background.RULES;
    }

    @Override
    protected Component titleText() {
        return Component.text(draft.type.title() + " · ", Text.CREAM).append(Component.text(draft.target.name(), Text.LAMP));
    }

    @Override
    protected void draw() {
        StaffRole role = plugin.settings().role(viewer);
        List<Rule> rules = plugin.settings().rules(draft.type);
        for (int i = 0; i < rules.size() && i < SLOTS.length; i++) {
            Rule r = rules.get(i);
            set(SLOTS[i], ruleItem(r, role), t -> {
                click();
                draft.rule = r;
                draft.term = null;
                go(new TermMenu(plugin, viewer, draft));
            });
        }
        if (rules.isEmpty()) {
            set(22, Items.button(fancy, "empty", Material.GLASS_BOTTLE, Items.title("Пунктов нет"), List.of(
                    Text.line("В config.yml нет пунктов с type: " + draft.type.name().toLowerCase(), Text.MUTED))));
        }

        set(45, Items.button(fancy, "close", Material.BARRIER, Items.title("Закрыть"), List.of()), t -> {
            click();
            close();
        });

        PunishType other = draft.type == PunishType.BAN ? PunishType.MUTE : PunishType.BAN;
        boolean canOther = role != null && role.max(other) != 0;
        set(47, Items.button(fancy, other == PunishType.MUTE ? "switch_mute" : "switch_ban",
                other == PunishType.MUTE ? Material.PAPER : Material.IRON_SWORD,
                Items.title(canOther ? "Переключить на «" + other.title() + "»" : other.title() + " — не для твоей роли",
                        canOther ? Text.LAMP : Text.DIM),
                List.of(Text.line("Сейчас: " + draft.type.title(), Text.MUTED))), t -> {
            if (!canOther) {
                error();
                return;
            }
            click();
            draft.type = other;
            go(new RulesMenu(plugin, viewer, draft));
        });

        set(49, Items.head(Bukkit.getOfflinePlayer(draft.target.id()), fancy, Items.title(draft.target.name(), Text.LAMP), headLore()));

        set(51, Items.button(fancy, "history", Material.BOOK, Items.title("История наказаний"), List.of(
                Text.kv("Всего", Integer.toString(draft.history.size()), Text.CREAM),
                Component.empty(),
                Text.hint("ЛКМ", "показать в чате"))), t -> {
            click();
            close();
            Bukkit.getScheduler().runTask(plugin, () -> viewer.performCommand("history " + draft.target.name()));
        });

        boolean canKick = viewer.hasPermission("arbuzik.mod.kick") && draft.target.online() != null && draft.target.online().isOnline();
        set(53, Items.button(fancy, canKick ? "kick" : "kick_off", Material.LEATHER_BOOTS,
                Items.title(canKick ? "Кикнуть" : "Кикнуть — игрок не в сети", canKick ? Text.CREAM : Text.DIM), List.of(
                        Text.line("Выкинуть с сервера без бана.", Text.MUTED),
                        Component.empty(),
                        Text.hint("ЛКМ", "написать причину и кикнуть"))), t -> {
            if (!canKick) {
                error();
                return;
            }
            click();
            Dialogs.text(plugin, viewer, "Кик · " + draft.target.name(), "Коротко: за что кикаем (игрок это увидит).", "",
                    text -> {
                        String err = plugin.punish().deny(viewer, draft.target, PunishType.KICK, 0);
                        if (err != null) {
                            plugin.send(viewer, "<#FF6B6B>" + Text.escape(err));
                            return;
                        }
                        plugin.punish().punish(viewer, draft.target, PunishType.KICK, null,
                                text.isBlank() ? "Кик модератором" : text, 0, null);
                    },
                    () -> new RulesMenu(plugin, viewer, draft).open());
        });
    }

    private org.bukkit.inventory.ItemStack ruleItem(Rule r, StaffRole role) {
        int count = draft.count(r);
        long suggested = r.suggested(count);
        boolean allowed = Settings.allowed(role, r.type(), suggested);
        List<Component> lore = new ArrayList<>();
        for (String line : wrap(r.description(), 38)) {
            lore.add(Text.line(line, Text.MUTED));
        }
        lore.add(Component.empty());
        lore.add(Text.kv("Сроки", ladder(r), Text.CREAM));
        lore.add(Text.kv("Уже нарушал", count == 0 ? "ни разу" : count + " " + Text.plural(count, "раз", "раза", "раз"),
                count == 0 ? Text.RIND : Text.LAMP));
        lore.add(Text.kv("Предложим", Durations.human(suggested), allowed ? Text.LAMP : Text.BAD));
        if (!allowed) {
            lore.add(Text.line("Это дольше, чем можно твоей роли — выбери срок короче", Text.BAD));
            lore.add(Text.line("или позови админа.", Text.BAD));
        }
        lore.add(Component.empty());
        lore.add(Text.hint("ЛКМ", "выбрать срок"));
        var it = Items.button(fancy, "rule_" + r.icon(), fallback(r.icon()), Items.title(r.label(), Text.CREAM), lore);
        if (count > 0) {
            Items.counted(it, count);
        }
        return it;
    }

    private List<Component> headLore() {
        List<Component> lore = new ArrayList<>();
        long now = System.currentTimeMillis();
        Punishment ban = plugin.punish().ban(draft.target.id());
        Punishment mute = plugin.punish().mute(draft.target.id());
        lore.add(Text.kv("Сейчас", draft.target.online() != null ? "в сети" : "не в сети",
                draft.target.online() != null ? Text.RIND : Text.MUTED));
        if (ban != null) {
            lore.add(Text.kv("Бан", (ban.permanent() ? "навсегда" : Text.left(ban.left(now))) + " · " + ban.reason(), Text.BAD));
        }
        if (mute != null) {
            lore.add(Text.kv("Мут", (mute.permanent() ? "навсегда" : Text.left(mute.left(now))) + " · " + mute.reason(), Text.LAMP));
        }
        int shown = 0;
        for (Punishment p : draft.history) {
            if (shown == 0) {
                lore.add(Component.empty());
                lore.add(Text.line("Последние наказания:", Text.MUTED));
            }
            lore.add(Text.line("#" + p.id() + " " + p.type().title() + " · " + p.reason() + " · " + Text.date(p.createdAt()), Text.DIM));
            if (++shown >= 5) {
                break;
            }
        }
        if (draft.history.isEmpty()) {
            lore.add(Text.line("Раньше не наказывался — чистая история.", Text.RIND));
        }
        return lore;
    }

    static String ladder(Rule r) {
        StringBuilder b = new StringBuilder();
        for (long t : r.terms()) {
            if (!b.isEmpty()) {
                b.append(" → ");
            }
            b.append(Durations.human(t));
        }
        return b.toString();
    }

    static Material fallback(String icon) {
        return switch (icon) {
            case "cheat" -> Material.ENDER_EYE;
            case "bug" -> Material.SPIDER_EYE;
            case "grief" -> Material.TNT;
            case "theft" -> Material.CHEST;
            case "refuse" -> Material.WHITE_BANNER;
            case "multi" -> Material.ARMOR_STAND;
            case "scam" -> Material.GOLD_NUGGET;
            case "nick" -> Material.NAME_TAG;
            case "staff" -> Material.GOLDEN_HELMET;
            case "insult" -> Material.FIRE_CHARGE;
            case "family" -> Material.POPPY;
            case "spam" -> Material.PAPER;
            case "ads" -> Material.GOAT_HORN;
            case "toxic" -> Material.POISONOUS_POTATO;
            case "politics" -> Material.RED_BANNER;
            case "fake" -> Material.PUFFERFISH;
            default -> Material.BOOK;
        };
    }

    static List<String> wrap(String text, int width) {
        List<String> out = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : text.split(" ")) {
            if (!line.isEmpty() && line.length() + 1 + word.length() > width) {
                out.add(line.toString());
                line.setLength(0);
            }
            if (!line.isEmpty()) {
                line.append(' ');
            }
            line.append(word);
        }
        if (!line.isEmpty()) {
            out.add(line.toString());
        }
        return out;
    }
}
