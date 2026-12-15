package fun.arbuzikland.moderation.gui;

import fun.arbuzikland.moderation.ArbuzikModeration;
import fun.arbuzikland.moderation.service.CheckService;
import fun.arbuzikland.moderation.util.Durations;
import fun.arbuzikland.moderation.util.Text;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.action.DialogActionCallback;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.time.Duration;
import java.util.List;
import java.util.function.Consumer;

/**
 * Окна с полем ввода (Dialog API, 1.21.6+): сундук не умеет принимать текст, а это окно умеет —
 * в нём игрок вводит код AnyDesk, пишет модератору, а модератор — заметку к наказанию.
 * Ответ приходит в колбэк; колбэк живёт 15 минут и срабатывает один раз.
 */
public final class Dialogs {

    private static final ClickCallback.Options ONCE = ClickCallback.Options.builder()
            .uses(1).lifetime(Duration.ofMinutes(15)).build();

    private Dialogs() {}

    // ---------------------------------------------------------------- для игрока на проверке

    /** Ввод кода AnyDesk. */
    public static void anydesk(ArbuzikModeration plugin, Player p, CheckService.Check c, String error) {
        List<DialogBody> body = new java.util.ArrayList<>();
        if (error != null) {
            body.add(DialogBody.plainMessage(Component.text(error, Text.BAD), 300));
        }
        body.add(DialogBody.plainMessage(Component.text()
                .append(Component.text("1. ", Text.MELON)).append(Component.text("Скачай и открой AnyDesk (кнопка ниже).", Text.CREAM))
                .append(Component.newline())
                .append(Component.text("2. ", Text.MELON)).append(Component.text("Слева будет «Это рабочее место» — 9 или 10 цифр.", Text.CREAM))
                .append(Component.newline())
                .append(Component.text("3. ", Text.MELON)).append(Component.text("Впиши их сюда и нажми «Отправить».", Text.CREAM))
                .append(Component.newline())
                .append(Component.text("4. ", Text.MELON)).append(Component.text("Когда AnyDesk спросит — нажми «Принять».", Text.CREAM))
                .build(), 300));
        body.add(DialogBody.plainMessage(Component.text(
                "Модератор только посмотрит процессы и папку игры. Личные файлы никто не трогает.", Text.MUTED), 300));

        ActionButton send = ActionButton.builder(Component.text("Отправить код", Text.RIND))
                .tooltip(Component.text("Модератор получит код и подключится", Text.MUTED))
                .width(200)
                .action(DialogAction.customClick((DialogActionCallback) (view, audience) -> {
                    String raw = view.getText("code");
                    Bukkit.getScheduler().runTask(plugin, () -> {
                        CheckService.Check now = plugin.checks().get(p.getUniqueId());
                        if (now == null) {
                            return;
                        }
                        String err = plugin.checks().submitCode(p, raw == null ? "" : raw);
                        if (err != null) {
                            anydesk(plugin, p, now, err);
                        } else {
                            plugin.checks().dialogClosed(now);
                            new CheckMenu(plugin, p, now).open();
                        }
                    });
                }, ONCE))
                .build();
        ActionButton download = ActionButton.builder(Component.text("Скачать AnyDesk", Text.LAMP))
                .tooltip(Component.text(plugin.settings().anydeskUrl(), Text.MUTED))
                .width(200)
                .action(DialogAction.staticAction(ClickEvent.openUrl(plugin.settings().anydeskUrl())))
                .build();
        ActionButton back = backButton(plugin, p);

        Dialog dialog = Dialog.create(b -> b.empty()
                .base(DialogBase.builder(Component.text("Код AnyDesk", Text.MELON, TextDecoration.BOLD))
                        .externalTitle(Component.text("Проверка на читы"))
                        .canCloseWithEscape(false)
                        .pause(false)
                        .afterAction(DialogBase.DialogAfterAction.CLOSE)
                        .body(body)
                        .inputs(List.of(DialogInput.text("code", Component.text("Адрес AnyDesk", Text.CREAM))
                                .width(200)
                                .maxLength(40)
                                .initial(c.code == null ? "" : CheckService.spaced(c.code))
                                .build()))
                        .build())
                .type(DialogType.multiAction(List.of(send, download)).exitAction(back).columns(1).build()));
        plugin.checks().dialogOpened(c);
        p.closeInventory();
        p.showDialog(dialog);
    }

    /** «Точно признаться?» */
    public static void confess(ArbuzikModeration plugin, Player p, CheckService.Check c) {
        String term = Durations.human(plugin.settings().confessTerm());
        ActionButton yes = ActionButton.builder(Component.text("Да, признаюсь", Text.BAD))
                .tooltip(Component.text("Бан на " + term, Text.MUTED))
                .width(150)
                .action(DialogAction.customClick((DialogActionCallback) (view, audience) ->
                        Bukkit.getScheduler().runTask(plugin, () -> plugin.checks().confess(p)), ONCE))
                .build();
        ActionButton no = backButton(plugin, p);
        Dialog dialog = Dialog.create(b -> b.empty()
                .base(DialogBase.builder(Component.text("Признаться в читах?", Text.MELON, TextDecoration.BOLD))
                        .canCloseWithEscape(false)
                        .pause(false)
                        .afterAction(DialogBase.DialogAfterAction.CLOSE)
                        .body(List.of(DialogBody.plainMessage(Component.text()
                                .append(Component.text("Честность ценится: за признание бан мягче — ", Text.CREAM))
                                .append(Component.text(term, Text.LAMP))
                                .append(Component.text(". Если читы найдут на проверке — будет строже.", Text.CREAM))
                                .build(), 280)))
                        .build())
                .type(DialogType.confirmation(yes, no)));
        plugin.checks().dialogOpened(c);
        p.closeInventory();
        p.showDialog(dialog);
    }

    /** Написать модератору (из окна проверки чат не видно). */
    public static void message(ArbuzikModeration plugin, Player p, CheckService.Check c) {
        ActionButton send = ActionButton.builder(Component.text("Отправить", Text.RIND))
                .width(150)
                .action(DialogAction.customClick((DialogActionCallback) (view, audience) -> {
                    String text = view.getText("text");
                    Bukkit.getScheduler().runTask(plugin, () -> {
                        CheckService.Check now = plugin.checks().get(p.getUniqueId());
                        if (now == null) {
                            return;
                        }
                        if (text != null && !text.isBlank()) {
                            plugin.checks().fromTarget(p, text.trim());
                        }
                        plugin.checks().dialogClosed(now);
                        new CheckMenu(plugin, p, now).open();
                    });
                }, ONCE))
                .build();
        Dialog dialog = Dialog.create(b -> b.empty()
                .base(DialogBase.builder(Component.text("Сообщение модератору", Text.MELON, TextDecoration.BOLD))
                        .canCloseWithEscape(false)
                        .pause(false)
                        .afterAction(DialogBase.DialogAfterAction.CLOSE)
                        .body(List.of(DialogBody.plainMessage(Component.text(
                                "Например: «AnyDesk не скачивается» или «нужна минутка».", Text.MUTED), 280)))
                        .inputs(List.of(DialogInput.text("text", Component.text("Текст", Text.CREAM))
                                .width(280).maxLength(200).build()))
                        .build())
                .type(DialogType.multiAction(List.of(send)).exitAction(backButton(plugin, p)).columns(1).build()));
        plugin.checks().dialogOpened(c);
        p.closeInventory();
        p.showDialog(dialog);
    }

    private static ActionButton backButton(ArbuzikModeration plugin, Player p) {
        return ActionButton.builder(Component.text("Назад", Text.MUTED))
                .width(150)
                .action(DialogAction.customClick((DialogActionCallback) (view, audience) ->
                        Bukkit.getScheduler().runTask(plugin, () -> {
                            CheckService.Check now = plugin.checks().get(p.getUniqueId());
                            if (now != null) {
                                plugin.checks().dialogClosed(now);
                                new CheckMenu(plugin, p, now).open();
                            }
                        }), ONCE))
                .build();
    }

    // ---------------------------------------------------------------- для модератора

    /** Текстовое поле (заметка к наказанию, причина кика). Пустой ответ — тоже ответ. */
    public static void text(ArbuzikModeration plugin, Player p, String title, String hint, String initial,
                            Consumer<String> onDone, Runnable onBack) {
        ActionButton ok = ActionButton.builder(Component.text("Готово", Text.RIND))
                .width(150)
                .action(DialogAction.customClick((DialogActionCallback) (view, audience) -> {
                    String text = view.getText("text");
                    Bukkit.getScheduler().runTask(plugin, () -> onDone.accept(text == null ? "" : text.trim()));
                }, ONCE))
                .build();
        ActionButton back = ActionButton.builder(Component.text("Назад", Text.MUTED))
                .width(150)
                .action(DialogAction.customClick((DialogActionCallback) (view, audience) ->
                        Bukkit.getScheduler().runTask(plugin, onBack), ONCE))
                .build();
        Dialog dialog = Dialog.create(b -> b.empty()
                .base(DialogBase.builder(Component.text(title, Text.MELON, TextDecoration.BOLD))
                        .canCloseWithEscape(true)
                        .pause(false)
                        .afterAction(DialogBase.DialogAfterAction.CLOSE)
                        .body(List.of(DialogBody.plainMessage(Component.text(hint, Text.MUTED), 300)))
                        .inputs(List.of(DialogInput.text("text", Component.text("Текст", Text.CREAM))
                                .width(300).maxLength(256).initial(initial == null ? "" : initial).build()))
                        .build())
                .type(DialogType.confirmation(ok, back)));
        p.closeInventory();
        p.showDialog(dialog);
    }
}
