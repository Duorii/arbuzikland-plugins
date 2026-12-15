package fun.arbuzikland.api;

import com.google.gson.JsonObject;
import fun.arbuzikland.api.claim.ClaimInfo;
import fun.arbuzikland.api.claim.ClaimsApi;
import fun.arbuzikland.api.combat.CombatApi;
import fun.arbuzikland.api.economy.Currency;
import fun.arbuzikland.api.economy.EconomyApi;
import fun.arbuzikland.api.mod.ModApi;
import fun.arbuzikland.api.moderation.ModerationApi;
import fun.arbuzikland.api.rank.RankInfo;
import fun.arbuzikland.api.rank.RanksApi;
import fun.arbuzikland.api.stats.StatEntry;
import fun.arbuzikland.api.stats.StatsApi;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.ServicePriority;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Точка входа в общий API Арбузика. Сервисы живут в Bukkit ServicesManager: каждый плагин
 * регистрирует то, за что отвечает, а остальные берут через этот класс.
 *
 * <pre>{@code
 * if (ArbuzikApi.combat().inCombat(player.getUniqueId())) { ... }
 * ArbuzikApi.stats().add(player.getUniqueId(), Stats.FISH_CAUGHT, 1);
 * }</pre>
 *
 * <p>Если поставщика нет (плагин не стоит или выключен), методы возвращают безопасную «пустышку»:
 * никто не в бою, рангов нет, денег не списать. Проверить наличие — {@link #has(Class)}.</p>
 *
 * <p>Плагинам, которые должны работать и без ядра, нужно {@code softdepend: [ArbuzikLand_Core]}
 * и трогать классы этого пакета, только если {@code ArbuzikLand_Core} включён.</p>
 */
public final class ArbuzikApi {
    private ArbuzikApi() {}

    /** Версия API. Растёт при добавлении методов; старые методы не удаляются. */
    public static final int VERSION = 1;

    /** Ранги (ArbuzikLand_Ranks). */
    public static RanksApi ranks() {
        return get(RanksApi.class, NoRanks.INSTANCE);
    }

    /** Бой и личный PvP (ArbuzikLand_PvP). */
    public static CombatApi combat() {
        return get(CombatApi.class, NoCombat.INSTANCE);
    }

    /** Приваты (ArbuzikLand_Claims). */
    public static ClaimsApi claims() {
        return get(ClaimsApi.class, NoClaims.INSTANCE);
    }

    /** Монеты и ломтики (ArbuzikLand_Core). */
    public static EconomyApi economy() {
        return get(EconomyApi.class, NoEconomy.INSTANCE);
    }

    /** Статистика (ArbuzikLand_Core). */
    public static StatsApi stats() {
        return get(StatsApi.class, NoStats.INSTANCE);
    }

    /** Связь с модом (ArbuzikLand_Core). */
    public static ModApi mod() {
        return get(ModApi.class, NoMod.INSTANCE);
    }

    /** Ваниш, заморозка, мут (ArbuzikLand_Moderation). */
    public static ModerationApi moderation() {
        return get(ModerationApi.class, NoModeration.INSTANCE);
    }

    /** Есть ли живой поставщик сервиса. */
    public static boolean has(Class<?> service) {
        RegisteredServiceProvider<?> rsp = Bukkit.getServicesManager().getRegistration(service);
        return rsp != null && rsp.getPlugin().isEnabled();
    }

    /** Зарегистрировать свою реализацию. ServicesManager сам снимет её, когда плагин выключится. */
    public static <T> void provide(Class<T> service, T impl, Plugin plugin) {
        Bukkit.getServicesManager().register(service, impl, plugin, ServicePriority.Normal);
    }

    private static <T> T get(Class<T> service, T fallback) {
        RegisteredServiceProvider<T> rsp = Bukkit.getServicesManager().getRegistration(service);
        return rsp != null && rsp.getPlugin().isEnabled() ? rsp.getProvider() : fallback;
    }

    // ================================================================= пустышки

    private enum NoRanks implements RanksApi {
        INSTANCE;
        private static final RankInfo DEFAULT = new RankInfo("default", "Игрок", "sprout", "#A8D5A2", 0, true);
        @Override public List<RankInfo> ladder() { return List.of(DEFAULT); }
        @Override public Optional<RankInfo> byId(String id) { return DEFAULT.id().equals(id) ? Optional.of(DEFAULT) : Optional.empty(); }
        @Override public RankInfo rank(UUID player) { return DEFAULT; }
        @Override public Optional<Instant> until(UUID player) { return Optional.empty(); }
        @Override public String nameColor(UUID player) { return null; }
    }

    private enum NoCombat implements CombatApi {
        INSTANCE;
        @Override public boolean inCombat(UUID player) { return false; }
        @Override public long combatLeftMs(UUID player) { return 0; }
        @Override public UUID opponent(UUID player) { return null; }
        @Override public boolean pvpEnabled(UUID player) { return false; }
        @Override public boolean newbieProtected(UUID player) { return false; }
        @Override public long protectionLeftMs(UUID player) { return 0; }
        @Override public boolean canFight(Player player) { return true; }
    }

    private enum NoClaims implements ClaimsApi {
        INSTANCE;
        @Override public Optional<ClaimInfo> claimAt(Location location) { return Optional.empty(); }
        @Override public List<ClaimInfo> claimsOf(UUID owner) { return List.of(); }
    }

    private enum NoEconomy implements EconomyApi {
        INSTANCE;
        @Override public boolean ready(Currency currency) { return false; }
        @Override public long balance(UUID player, Currency currency) { return 0; }
        @Override public boolean take(UUID player, Currency currency, long amount, String reason) { return amount == 0; }
        @Override public boolean give(UUID player, Currency currency, long amount, String reason) { return amount == 0; }
    }

    private enum NoStats implements StatsApi {
        INSTANCE;
        @Override public String season() { return ""; }
        @Override public void add(UUID player, String key, long delta) {}
        @Override public void max(UUID player, String key, long value) {}
        @Override public long cached(UUID player, String key) { return 0; }
        @Override public CompletableFuture<Long> load(UUID player, String key, boolean allTime) { return CompletableFuture.completedFuture(0L); }
        @Override public CompletableFuture<List<StatEntry>> top(String key, int limit, boolean allTime) { return CompletableFuture.completedFuture(List.of()); }
    }

    private enum NoModeration implements ModerationApi {
        INSTANCE;
        @Override public boolean vanished(Player player) {
            for (var m : player.getMetadata("vanished")) {
                if (m.asBoolean()) return true;
            }
            return false;
        }
        @Override public boolean frozen(UUID player) { return false; }
        @Override public boolean muted(UUID player) { return false; }
    }

    private enum NoMod implements ModApi {
        INSTANCE;
        @Override public boolean hasMod(Player player) {
            for (String ch : player.getListeningPluginChannels()) {
                if (ch.startsWith("arbuzik:")) return true;
            }
            return false;
        }
        @Override public boolean listens(Player player, String channel) { return player.getListeningPluginChannels().contains(channel); }
        @Override public boolean send(Player player, String type, JsonObject data) { return false; }
        @Override public void broadcast(String type, JsonObject data) {}
        @Override public boolean sendRaw(Player player, String channel, String json) { return false; }
    }
}
