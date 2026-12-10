package fun.arbuzikland.hud.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.List;
import java.util.Locale;

/** Сообщения игрокам из config.yml (раздел messages) и форматирование чисел. */
public final class Messages {

    public static final MiniMessage MM = MiniMessage.miniMessage();

    private final JavaPlugin plugin;
    private Component prefix = Component.empty();

    public Messages(JavaPlugin plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        prefix = MM.deserialize(cfg().getString("messages.prefix", ""));
    }

    private FileConfiguration cfg() {
        return plugin.getConfig();
    }

    public Component get(String key, TagResolver... resolvers) {
        String raw = cfg().getString("messages." + key, "<red>messages." + key);
        return MM.deserialize(raw, TagResolver.resolver(resolvers));
    }

    /** Сообщение с арбузным префиксом. */
    public void send(CommandSender to, String key, TagResolver... resolvers) {
        to.sendMessage(prefix.append(get(key, resolvers)));
    }

    /**
     * Сообщение, где ник подставляется прямо в текст (нужно для click/hover-аргументов,
     * куда обычные плейсхолдеры MiniMessage не попадают). Ник очищается до [A-Za-z0-9_].
     */
    public void sendWithName(CommandSender to, String key, String tag, String name) {
        String safe = name.replaceAll("[^A-Za-z0-9_]", "");
        String raw = cfg().getString("messages." + key, "<red>messages." + key);
        to.sendMessage(prefix.append(MM.deserialize(raw.replace("<" + tag + ">", safe))));
    }

    /** Многострочное сообщение без префикса. */
    public void sendList(CommandSender to, String key) {
        List<String> lines = cfg().getStringList("messages." + key);
        for (String line : lines) {
            to.sendMessage(MM.deserialize(line));
        }
    }

    /** 1 ломтик, 2 ломтика, 5 ломтиков. */
    public static String slicesWord(long n) {
        long abs = Math.abs(n);
        long mod100 = abs % 100;
        long mod10 = abs % 10;
        if (mod100 >= 11 && mod100 <= 14) {
            return "ломтиков";
        }
        if (mod10 == 1) {
            return "ломтик";
        }
        if (mod10 >= 2 && mod10 <= 4) {
            return "ломтика";
        }
        return "ломтиков";
    }

    /** 12345 → «12 345». */
    public static String number(long n) {
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.ROOT);
        symbols.setGroupingSeparator(' ');
        return new DecimalFormat("#,##0", symbols).format(n);
    }

    /** Монеты: целые без копеек, иначе с двумя знаками. */
    public static String money(double value) {
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.ROOT);
        symbols.setGroupingSeparator(' ');
        symbols.setDecimalSeparator(',');
        if (Math.abs(value - Math.rint(value)) < 0.005) {
            return new DecimalFormat("#,##0", symbols).format(Math.rint(value));
        }
        return new DecimalFormat("#,##0.00", symbols).format(value);
    }
}
