package fun.arbuzikland.claims;

import dev.espi.protectionstones.PSRegion;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.function.BiConsumer;

/**
 * Окошки ввода (Dialog API 1.21.7+): ник нового участника, новое название и подтверждения.
 * Игроку не нужно ничего печатать в чат — всё в одном окне, кнопки «Готово» и «Отмена».
 * Отмена (и Esc) возвращают в меню привата.
 */
final class Dialogs {
    private static final ClickCallback.Options ONCE = ClickCallback.Options.builder()
            .uses(1).lifetime(Duration.ofMinutes(5)).build();

    private final ArbuzikClaims plugin;

    Dialogs(ArbuzikClaims plugin) {
        this.plugin = plugin;
    }

    void addMember(Player p, RegionRef ref) {
        PSRegion r = plugin.ownedRegion(p, ref);
        if (r == null) return;
        Dialog d = Dialog.create(f -> f.empty()
                .base(DialogBase.builder(Art.name("Добавить участника", Art.RIND))
                        .canCloseWithEscape(true)
                        .body(List.of(DialogBody.plainMessage(Component.text()
                                .append(Art.line("Приват «" + ArbuzikClaims.title(r) + "». ", Art.CREAM))
                                .append(Art.line("Участник сможет строить, ломать и открывать сундуки. "
                                        + "Игрок должен хотя бы раз зайти на сервер.", Art.MUTED))
                                .build(), 260)))
                        .inputs(List.of(DialogInput.text("nick", Art.line("Ник игрока", Art.CREAM))
                                .maxLength(16).width(220).build()))
                        .build())
                .type(DialogType.confirmation(
                        button("Добавить", Art.RIND, (view, who) -> {
                            String nick = view.getText("nick");
                            plugin.addMember(p, ref, nick == null ? "" : nick.strip());
                        }),
                        back(p, ref))));
        p.showDialog(d);
    }

    void rename(Player p, RegionRef ref) {
        PSRegion r = plugin.ownedRegion(p, ref);
        if (r == null) return;
        String current = r.getName() == null ? "" : r.getName();
        Dialog d = Dialog.create(f -> f.empty()
                .base(DialogBase.builder(Art.name("Название привата", Art.LAMP))
                        .canCloseWithEscape(true)
                        .body(List.of(DialogBody.plainMessage(Art.line(
                                "До 32 символов: буквы, цифры, пробел, дефис. Его увидят все, кто зайдёт к тебе в гости.", Art.MUTED), 260)))
                        .inputs(List.of(DialogInput.text("title", Art.line("Название", Art.CREAM))
                                .initial(current).maxLength(32).width(220).build()))
                        .build())
                .type(DialogType.confirmation(
                        button("Сохранить", Art.LAMP, (view, who) -> {
                            String t = view.getText("title");
                            plugin.rename(p, ref, t == null ? "" : t.strip());
                        }),
                        back(p, ref))));
        p.showDialog(d);
    }

    void confirmRemove(Player p, RegionRef ref, UUID target) {
        String nick = ArbuzikClaims.name(target);
        Dialog d = Dialog.create(f -> f.empty()
                .base(DialogBase.builder(Art.name("Убрать " + nick + "?", Art.BAD))
                        .canCloseWithEscape(true)
                        .body(List.of(DialogBody.plainMessage(Art.line(
                                nick + " больше не сможет строить и открывать сундуки в этом привате.", Art.MUTED), 260)))
                        .build())
                .type(DialogType.confirmation(
                        button("Убрать", Art.BAD, (view, who) -> plugin.remove(p, ref, target)),
                        back(p, ref))));
        p.showDialog(d);
    }

    void confirmPromote(Player p, RegionRef ref, UUID target) {
        String nick = ArbuzikClaims.name(target);
        Dialog d = Dialog.create(f -> f.empty()
                .base(DialogBase.builder(Art.name("Сделать " + nick + " совладельцем?", Art.LAMP))
                        .canCloseWithEscape(true)
                        .body(List.of(DialogBody.plainMessage(Art.line(
                                "Совладелец может всё то же, что и ты: добавлять и убирать участников, "
                                        + "включать PvP и переименовывать приват. Доверяй только лучшим друзьям!", Art.MUTED), 260)))
                        .build())
                .type(DialogType.confirmation(
                        button("Да, доверяю", Art.LAMP, (view, who) -> plugin.promote(p, ref, target)),
                        back(p, ref))));
        p.showDialog(d);
    }

    private ActionButton button(String label, net.kyori.adventure.text.format.TextColor color,
                                BiConsumer<io.papermc.paper.dialog.DialogResponseView, net.kyori.adventure.audience.Audience> then) {
        return ActionButton.builder(Art.name(label, color))
                .width(110)
                .action(DialogAction.customClick((view, audience) ->
                        Bukkit.getScheduler().runTask(plugin, () -> then.accept(view, audience)), ONCE))
                .build();
    }

    private ActionButton back(Player p, RegionRef ref) {
        return ActionButton.builder(Art.name("Отмена", Art.MUTED))
                .width(110)
                .action(DialogAction.customClick((view, audience) ->
                        Bukkit.getScheduler().runTask(plugin, () -> plugin.openMenu(p, ref)), ONCE))
                .build();
    }
}
