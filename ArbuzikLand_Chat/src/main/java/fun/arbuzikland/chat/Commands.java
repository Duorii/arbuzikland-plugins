package fun.arbuzikland.chat;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.List;

/**
 * /g и /l — написать в глобальный или локальный чат;
 * /оповещение (announce) — уведомления-баннеры: список, показать, тест, сказать, перезагрузить.
 */
public final class Commands {

    private final ArbuzikChat plugin;

    public Commands(ArbuzikChat plugin) {
        this.plugin = plugin;
    }

    public void register() {
        plugin.getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> {
            io.papermc.paper.command.brigadier.Commands r = event.registrar();
            r.register(channel("g", ChatListener.Channel.GLOBAL).build(), "Написать в глобальный чат", List.of("гл", "global"));
            r.register(channel("l", ChatListener.Channel.LOCAL).build(), "Написать в локальный чат", List.of("лк", "local"));
            r.register(announce("оповещение").build(), "Уведомления-баннеры Arbuzik Land", List.of("announce", "оповещения"));
        });
    }

    private LiteralArgumentBuilder<CommandSourceStack> channel(String name, ChatListener.Channel ch) {
        return io.papermc.paper.command.brigadier.Commands.literal(name)
                .requires(s -> s.getExecutor() instanceof Player)
                .then(io.papermc.paper.command.brigadier.Commands.argument("сообщение", StringArgumentType.greedyString())
                        .executes(ctx -> {
                            if (ctx.getSource().getExecutor() instanceof Player p && ChatListener.INSTANCE != null) {
                                String text = StringArgumentType.getString(ctx, "сообщение");
                                ChatListener.INSTANCE.chatAs(p, ch, text);
                            }
                            return Command.SINGLE_SUCCESS;
                        }));
    }

    private SuggestionProvider<CommandSourceStack> ids() {
        return (ctx, b) -> {
        for (String id : this.plugin.settings().announcements().keySet()) {
            if (id.startsWith(b.getRemainingLowerCase())) b.suggest(id);
        }
        return b.buildFuture();
        };
    }

    private final SuggestionProvider<CommandSourceStack> styles = (ctx, b) -> {
        for (String s : Glyphs.STYLES) if (s.startsWith(b.getRemainingLowerCase())) b.suggest(s);
        return b.buildFuture();
    };

    private LiteralArgumentBuilder<CommandSourceStack> announce(String name) {
        var root = io.papermc.paper.command.brigadier.Commands.literal(name)
                .requires(s -> s.getSender().hasPermission("arbuzik.chat.admin"))
                .executes(ctx -> help(ctx.getSource().getSender()));
        for (String w : List.of("перезагрузить", "reload")) {
            root.then(io.papermc.paper.command.brigadier.Commands.literal(w).executes(ctx -> {
                plugin.loadSettings();
                plugin.message(ctx.getSource().getSender(), "reloaded");
                return Command.SINGLE_SUCCESS;
            }));
        }
        for (String w : List.of("список", "list")) {
            root.then(io.papermc.paper.command.brigadier.Commands.literal(w).executes(ctx -> {
                CommandSender s = ctx.getSource().getSender();
                Settings st = plugin.settings();
                s.sendMessage(plugin.parse("<#ff8ac4>Уведомления</#ff8ac4> <#9b88b0>(каждые " + st.intervalMinutes()
                        + " мин, " + (st.announceEnabled() ? "включены" : "выключены") + "):", false));
                for (Settings.Announcement a : st.announcements().values()) {
                    s.sendMessage(plugin.parse("<#9b88b0> • <click:run_command:'/оповещение тест " + a.id() + "'>"
                            + "<hover:show_text:'Показать только себе'><#7dff9a>" + a.id() + "</#7dff9a></hover></click>"
                            + " <#6f6280>[" + a.style() + "]</#6f6280> <#d8cde6><text>", false,
                            Placeholder.unparsed("text", String.join(" ", a.lines()).replaceAll("<[^>]*>", ""))));
                }
                return Command.SINGLE_SUCCESS;
            }));
        }
        for (String w : List.of("показать", "send")) {
            root.then(io.papermc.paper.command.brigadier.Commands.literal(w)
                    .then(io.papermc.paper.command.brigadier.Commands.argument("id", StringArgumentType.word()).suggests(ids())
                            .executes(ctx -> send(ctx, false))));
        }
        for (String w : List.of("тест", "preview")) {
            root.then(io.papermc.paper.command.brigadier.Commands.literal(w)
                    .then(io.papermc.paper.command.brigadier.Commands.argument("id", StringArgumentType.word()).suggests(ids())
                            .executes(ctx -> send(ctx, true))));
        }
        for (String w : List.of("сказать", "say")) {
            root.then(io.papermc.paper.command.brigadier.Commands.literal(w)
                    .then(io.papermc.paper.command.brigadier.Commands.argument("стиль", StringArgumentType.word()).suggests(styles)
                            .then(io.papermc.paper.command.brigadier.Commands.argument("текст", StringArgumentType.greedyString())
                                    .executes(ctx -> {
                                        String style = StringArgumentType.getString(ctx, "стиль").toLowerCase();
                                        if (!Glyphs.STYLES.contains(style)) style = "arbuz";
                                        String text = StringArgumentType.getString(ctx, "текст");
                                        int n = plugin.broadcast(style, List.of(text), Bukkit.getOnlinePlayers());
                                        plugin.message(ctx.getSource().getSender(), "sent", Placeholder.unparsed("count", String.valueOf(n)));
                                        return Command.SINGLE_SUCCESS;
                                    }))));
        }
        return root;
    }

    private int send(CommandContext<CommandSourceStack> ctx, boolean onlyMe) {
        CommandSender s = ctx.getSource().getSender();
        String id = StringArgumentType.getString(ctx, "id");
        Settings.Announcement a = plugin.settings().announcements().get(id);
        if (a == null) {
            plugin.message(s, "unknown-announcement", Placeholder.unparsed("id", id));
            return 0;
        }
        if (onlyMe) {
            if (s instanceof Player p) {
                plugin.cache().refresh(p);
                p.sendMessage(plugin.banner(a.style(), a.lines(), p));
            } else {
                s.sendMessage(plugin.banner(a.style(), a.lines(), s));
            }
            return Command.SINGLE_SUCCESS;
        }
        int n = plugin.broadcast(a.style(), a.lines(), Bukkit.getOnlinePlayers());
        plugin.message(s, "sent", Placeholder.unparsed("count", String.valueOf(n)));
        return Command.SINGLE_SUCCESS;
    }

    private int help(CommandSender s) {
        s.sendMessage(plugin.parse("""
                <#ff8ac4>Уведомления Arbuzik Land</#ff8ac4>
                <#7dff9a>/оповещение список</#7dff9a> <#9b88b0>— все уведомления из config.yml
                <#7dff9a>/оповещение показать <id></#7dff9a> <#9b88b0>— показать всем сейчас
                <#7dff9a>/оповещение тест <id></#7dff9a> <#9b88b0>— показать только себе
                <#7dff9a>/оповещение сказать <стиль> <текст></#7dff9a> <#9b88b0>— разовый баннер (arbuz, event, alert)
                <#7dff9a>/оповещение перезагрузить</#7dff9a> <#9b88b0>— перечитать config.yml""", false));
        return Command.SINGLE_SUCCESS;
    }
}
