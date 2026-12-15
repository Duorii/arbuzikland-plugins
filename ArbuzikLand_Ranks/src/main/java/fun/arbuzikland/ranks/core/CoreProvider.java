package fun.arbuzikland.ranks.core;

import fun.arbuzikland.api.ArbuzikApi;
import fun.arbuzikland.api.event.RankChangeEvent;
import fun.arbuzikland.api.rank.RankInfo;
import fun.arbuzikland.api.rank.RanksApi;
import fun.arbuzikland.api.rank.RoleInfo;
import fun.arbuzikland.ranks.ArbuzikRanks;
import fun.arbuzikland.ranks.hook.LuckHook;
import fun.arbuzikland.ranks.util.Rank;
import fun.arbuzikland.ranks.util.Role;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** {@link RanksApi} поверх RankService и LuckPerms. Загружается, только если ядро стоит. */
final class CoreProvider implements RanksApi {
    private final ArbuzikRanks plugin;

    private CoreProvider(ArbuzikRanks plugin) {
        this.plugin = plugin;
    }

    static void register(ArbuzikRanks plugin) {
        ArbuzikApi.provide(RanksApi.class, new CoreProvider(plugin), plugin);
    }

    static RankInfo info(Rank r) {
        return new RankInfo(r.id(), r.name(), r.glyph(), r.hex(), r.index(), r.isDefault());
    }

    static RoleInfo info(Role r) {
        return new RoleInfo(r.id(), r.name(), r.glyph(), r.hex(), r.staff() ? RoleInfo.Kind.STAFF : RoleInfo.Kind.MEDIA);
    }

    @Override
    public List<RankInfo> ladder() {
        return plugin.settings().ranks().stream().map(CoreProvider::info).toList();
    }

    @Override
    public Optional<RankInfo> byId(String id) {
        Rank r = plugin.settings().rank(id);
        return r == null ? Optional.empty() : Optional.of(info(r));
    }

    private LuckHook.Held held(UUID player) {
        Player p = Bukkit.getPlayer(player);
        return p != null ? plugin.service().held(p) : plugin.service().luck().held(player, plugin.settings());
    }

    @Override
    public RankInfo rank(UUID player) {
        Rank r = held(player).rank();
        return info(r != null ? r : plugin.settings().defaultRank());
    }

    @Override
    public Optional<Instant> until(UUID player) {
        return Optional.ofNullable(held(player).until());
    }

    @Override
    public Optional<RoleInfo> role(UUID player) {
        Role r = plugin.service().luck().role(player, plugin.settings());
        return r == null ? Optional.empty() : Optional.of(info(r));
    }

    @Override
    public String nameColor(UUID player) {
        String id = plugin.service().nameColor(player);
        if (id == null) return null;
        var c = plugin.settings().nameColors().get(id);
        return c == null ? null : c.value();
    }

    static void rankChanged(Player p, Rank from, Rank to) {
        Bukkit.getPluginManager().callEvent(new RankChangeEvent(p, from == null ? null : info(from), info(to)));
    }
}
