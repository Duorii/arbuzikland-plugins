package fun.arbuzikland.pvp;

import org.bukkit.configuration.file.FileConfiguration;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Настройки из config.yml, прочитанные один раз (а не на каждый удар). */
public record Settings(
        long protectionMs,
        boolean pvpAfterProtection,
        long toggleCooldownMs,
        long combatMs,
        Set<String> allowedCommands,
        long bodyMs,
        boolean announceBodies,
        EntryRule entryRule,
        double pushStrength,
        Set<String> disabledWorlds,
        boolean visualsAuto,
        boolean debug) {

    public enum EntryRule { COMBAT, PVP_ON, OFF }

    public static Settings load(FileConfiguration c) {
        Set<String> cmds = new HashSet<>();
        for (String s : c.getStringList("combat.allowed-commands")) {
            cmds.add(s.toLowerCase(Locale.ROOT).replaceFirst("^/", ""));
        }
        EntryRule rule = switch (c.getString("regions.block-entry", "combat").toLowerCase(Locale.ROOT)) {
            case "pvp-on", "pvp_on" -> EntryRule.PVP_ON;
            case "off", "none", "false" -> EntryRule.OFF;
            default -> EntryRule.COMBAT;
        };
        return new Settings(
                Math.max(0, c.getLong("newbie-protection-minutes", 60)) * 60_000L,
                c.getBoolean("pvp-after-protection", true),
                Math.max(0, c.getLong("toggle-cooldown-seconds", 300)) * 1000L,
                Math.max(1, c.getLong("combat.seconds", 30)) * 1000L,
                Set.copyOf(cmds),
                Math.max(5, c.getLong("combat-log.body-seconds", 300)) * 1000L,
                c.getBoolean("combat-log.announce", true),
                rule,
                Math.max(0.1, c.getDouble("regions.push-strength", 0.55)),
                Set.copyOf(lower(c.getStringList("disabled-worlds"))),
                !"never".equalsIgnoreCase(c.getString("visuals", "auto")),
                c.getBoolean("debug", false));
    }

    private static List<String> lower(List<String> in) {
        return in.stream().map(s -> s.toLowerCase(Locale.ROOT)).toList();
    }
}
