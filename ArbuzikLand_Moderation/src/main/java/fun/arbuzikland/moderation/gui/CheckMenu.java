package fun.arbuzikland.moderation.gui;

import fun.arbuzikland.moderation.ArbuzikModeration;
import fun.arbuzikland.moderation.service.CheckService;
import fun.arbuzikland.moderation.util.Durations;
import fun.arbuzikland.moderation.util.Text;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * Окно, которое видит игрок на проверке. Закрыть его можно (чтобы написать в чат), но через
 * несколько секунд тишины оно откроется снова. Слоты:
 * 4 — таймер, 13 — что происходит, 20 → 22 → 24 — три шага (скачать, ввести код, принять),
 * 38 — написать модератору, 42 — признаться, 49 — статус кода.
 */
public final class CheckMenu extends Menu {

    private final CheckService.Check check;

    public CheckMenu(ArbuzikModeration plugin, Player viewer, CheckService.Check check) {
        super(plugin, viewer);
        this.check = check;
    }

    @Override
    protected Background background() {
        return Background.CHECK;
    }

    @Override
    protected Component titleText() {
        return Component.text("Проверка на читы", Text.CREAM);
    }

    @Override
    public void tick() {
        drawTimer();
    }

    @Override
    protected void draw() {
        drawTimer();
        String staff = check.staffName;
        set(13, Items.button(fancy, "check_card", Material.SPYGLASS, Items.title("Тебя вызвали на проверку", Text.MELON), List.of(
                Text.kv("Проверяет", staff, Text.LAMP),
                Component.empty(),
                Text.line("Модератор подозревает читы — это не обвинение,", Text.MUTED),
                Text.line("а просьба показать, что всё честно.", Text.MUTED),
                Component.empty(),
                Text.line("Ходить, драться и писать команды нельзя,", Text.MUTED),
                Text.line("а вот головой крутить — сколько угодно 🙂", Text.MUTED),
                Component.empty(),
                Text.line("Выход с сервера = бан.", Text.BAD))));

        set(20, Items.button(fancy, "step_download", Material.COMPASS, Items.title("1. Скачай AnyDesk", Text.LAMP), List.of(
                Text.line("Бесплатная программа для удалённого", Text.MUTED),
                Text.line("доступа. Ссылка — в окне ввода кода.", Text.MUTED),
                Component.empty(),
                Text.hint("ЛКМ", "открыть окно с кодом и ссылкой"))), t -> openCode());

        boolean sent = check.code != null;
        set(22, Items.glow(Items.button(fancy, sent ? "step_code_done" : "step_code", Material.NAME_TAG,
                Items.title(sent ? "2. Код отправлен ✔" : "2. Введи код AnyDesk", Text.RIND), List.of(
                        sent ? Text.kv("Твой код", CheckService.spaced(check.code), Text.CREAM)
                                : Text.line("9–10 цифр из поля «Это рабочее место».", Text.MUTED),
                        Component.empty(),
                        Text.hint("ЛКМ", sent ? "исправить код" : "ввести код")))), t -> openCode());

        set(24, Items.button(fancy, "step_accept", Material.LIME_DYE, Items.title("3. Прими подключение", Text.CREAM), List.of(
                Text.line("Когда AnyDesk спросит про подключение", Text.MUTED),
                Text.line("модератора — нажми «Принять».", Text.MUTED),
                Text.line("Не закрывай AnyDesk до конца проверки.", Text.MUTED))));

        List<Component> chat = new ArrayList<>();
        chat.add(Text.line("Из этого окна чат не видно — напиши здесь.", Text.MUTED));
        List<String> lines;
        synchronized (check.staffLines) {
            lines = List.copyOf(check.staffLines);
        }
        if (!lines.isEmpty()) {
            chat.add(Component.empty());
            chat.add(Text.line("Модератор пишет:", Text.LAMP));
            for (String l : lines) {
                chat.add(Text.line("» " + cut(l), Text.CREAM));
            }
        }
        chat.add(Component.empty());
        chat.add(Text.hint("ЛКМ", "написать модератору"));
        drawChat(chat, lines.size());

        set(42, Items.button(fancy, "confess", Material.WHITE_BANNER, Items.title("Признаться в читах", Text.BAD), List.of(
                Text.line("Честно — значит мягче:", Text.MUTED),
                Text.kv("Бан", Durations.human(plugin.settings().confessTerm()), Text.LAMP),
                Text.line("вместо строгого, если читы найдут.", Text.MUTED),
                Component.empty(),
                Text.hint("ЛКМ", "признаться (спросим ещё раз)"))), t -> {
            click();
            Dialogs.confess(plugin, viewer, check);
        });

        set(49, Items.button(fancy, sent ? "status_ok" : "status_wait", sent ? Material.LIME_CONCRETE : Material.ORANGE_CONCRETE,
                Items.title(sent ? "Ждём модератора" : "Ждём твой код", sent ? Text.RIND : Text.LAMP), List.of(
                        Text.line(sent ? "Таймер остановлен. Модератор подключится" : "Пока кода нет — таймер идёт.",
                                Text.MUTED),
                        Text.line(sent ? "к тебе через AnyDesk." : "Успей до конца времени.", Text.MUTED))));
    }

    private void drawChat(List<Component> lore, int count) {
        var it = Items.button(fancy, count > 0 ? "chat_new" : "chat", Material.WRITABLE_BOOK,
                Items.title("Написать модератору", Text.CREAM), lore);
        if (count > 0) {
            Items.counted(it, count);
        }
        set(38, it, t -> {
            click();
            Dialogs.message(plugin, viewer, check);
        });
    }

    private void drawTimer() {
        long now = System.currentTimeMillis();
        long left = check.left(now);
        long minutes = Math.max(1, (left + 59_999) / 60_000);
        boolean paused = check.paused();
        var it = Items.button(fancy, paused ? "timer_pause" : (left < 60_000 ? "timer_red" : "timer"), Material.CLOCK,
                Items.title((paused ? "Пауза · " : "Осталось ") + CheckService.clock(left), paused ? Text.RIND : left < 60_000 ? Text.BAD : Text.LAMP),
                List.of(Text.line(paused ? "Таймер стоит, пока модератор подключается." : "Не успеешь — бан как за отказ от проверки.",
                        Text.MUTED)));
        set(4, Items.counted(it, minutes));
    }

    private void openCode() {
        click();
        Dialogs.anydesk(plugin, viewer, check, null);
    }

    private static String cut(String s) {
        return s.length() > 40 ? s.substring(0, 39) + "…" : s;
    }
}
