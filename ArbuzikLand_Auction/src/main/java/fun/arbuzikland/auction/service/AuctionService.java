package fun.arbuzikland.auction.service;

import fun.arbuzikland.auction.util.CoreLink;
import fun.arbuzikland.auction.ArbuzikAuction;
import fun.arbuzikland.auction.model.Category;
import fun.arbuzikland.auction.model.Lot;
import fun.arbuzikland.auction.model.SortMode;
import fun.arbuzikland.auction.model.StoredItem;
import fun.arbuzikland.auction.storage.AuctionStorage;
import fun.arbuzikland.auction.util.Settings;
import fun.arbuzikland.auction.util.Text;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;
import java.util.UUID;

/**
 * Сердце аукциона. Все лоты и склад — в памяти, меняются только в главном потоке
 * (поэтому две покупки одного лота не могут пройти одновременно), а база догоняет в фоне.
 */
public final class AuctionService {

    private final ArbuzikAuction plugin;
    private final AuctionStorage storage;
    private final Map<Long, Lot> lots = new LinkedHashMap<>();
    private final Map<Long, StoredItem> stored = new LinkedHashMap<>();
    private long nextLotId;
    private long nextStoredId;

    public AuctionService(ArbuzikAuction plugin, AuctionStorage storage, AuctionStorage.Loaded loaded) {
        this.plugin = plugin;
        this.storage = storage;
        for (Lot l : loaded.lots()) {
            lots.put(l.id(), l);
        }
        for (StoredItem s : loaded.stored()) {
            stored.put(s.id(), s);
        }
        nextLotId = loaded.maxLotId() + 1;
        nextStoredId = loaded.maxStoredId() + 1;
    }

    private Settings cfg() {
        return plugin.settings();
    }

    // ---------- чтение ----------

    public Lot lot(long id) {
        Lot l = lots.get(id);
        return l == null || l.expired(System.currentTimeMillis()) ? null : l;
    }

    public List<Lot> browse(Category category, SortMode sort) {
        long now = System.currentTimeMillis();
        List<Lot> out = new ArrayList<>();
        for (Lot l : lots.values()) {
            if (!l.expired(now) && category.matches(l.sample())) {
                out.add(l);
            }
        }
        out.sort(sort.comparator());
        return out;
    }

    public List<Lot> lotsOf(UUID seller) {
        long now = System.currentTimeMillis();
        List<Lot> out = new ArrayList<>();
        for (Lot l : lots.values()) {
            if (l.seller().equals(seller) && !l.expired(now)) {
                out.add(l);
            }
        }
        out.sort(Comparator.comparingLong(Lot::createdAt).reversed());
        return out;
    }

    public int activeCount(UUID seller) {
        return lotsOf(seller).size();
    }

    public List<StoredItem> storedOf(UUID owner) {
        List<StoredItem> out = new ArrayList<>();
        for (StoredItem s : stored.values()) {
            if (s.owner().equals(owner)) {
                out.add(s);
            }
        }
        out.sort(Comparator.comparingLong(StoredItem::storedAt).reversed());
        return out;
    }

    public int totalLots() {
        long now = System.currentTimeMillis();
        int n = 0;
        for (Lot l : lots.values()) {
            if (!l.expired(now)) {
                n++;
            }
        }
        return n;
    }

    /** Самая низкая цена за штуку среди таких же предметов (подсказка продавцу). */
    public OptionalLong cheapestSimilar(ItemStack sample, UUID except) {
        long now = System.currentTimeMillis();
        double best = Double.MAX_VALUE;
        for (Lot l : lots.values()) {
            if (l.expired(now) || l.seller().equals(except)) {
                continue;
            }
            if (l.sample().isSimilar(sample)) {
                best = Math.min(best, l.unitPrice());
            }
        }
        return best == Double.MAX_VALUE ? OptionalLong.empty() : OptionalLong.of(Math.max(1, Math.round(best)));
    }

    // ---------- продажа ----------

    /**
     * Выставить n штук предмета (берутся из инвентаря) за общую цену price.
     * whole — продаётся только целиком. Сообщения игроку пишет сам.
     */
    public boolean sell(Player p, ItemStack sample, int amount, long price, boolean whole) {
        Settings s = cfg();
        if (!plugin.economy().ready()) {
            plugin.send(p, "<#FF6B6B>Аукцион сейчас отдыхает: не работает экономика. Сообщи админу.");
            return false;
        }
        if (sample == null || sample.getType().isAir()) {
            plugin.send(p, "<#FF6B6B>Сначала выбери предмет.");
            return false;
        }
        if (s.blacklist().contains(sample.getType())) {
            plugin.send(p, "<#FF6B6B>Этот предмет нельзя продавать на аукционе.");
            return false;
        }
        if (amount < 1 || amount > s.maxAmountPerLot()) {
            plugin.send(p, "<#FF6B6B>Количество — от 1 до " + Text.num(s.maxAmountPerLot()) + " шт.");
            return false;
        }
        if (price < s.minPrice() || price > s.maxPrice()) {
            plugin.send(p, "<#FF6B6B>Цена — от " + Text.num(s.minPrice()) + " до " + Text.num(s.maxPrice()) + ".");
            return false;
        }
        if (!whole && price < amount) {
            plugin.send(p, "<#FF6B6B>Цена должна быть хотя бы 1 монета за штуку: для " + Text.pieces(amount)
                    + " — от " + Text.coins(amount) + ". Или продай целиком: <#FFD35A>/ah sell " + price + " full</#FFD35A>");
            return false;
        }
        if (activeCount(p.getUniqueId()) >= s.maxLotsPerPlayer()) {
            plugin.send(p, "<#FF6B6B>У тебя уже " + s.maxLotsPerPlayer() + " лотов — это максимум. Сними что-нибудь в «Мои товары».");
            return false;
        }
        if (!Inventories.remove(p, sample, amount)) {
            plugin.send(p, "<#FF6B6B>У тебя нет столько этих предметов.");
            return false;
        }
        long now = System.currentTimeMillis();
        Lot lot = new Lot(nextLotId++, p.getUniqueId(), p.getName(), sample, amount, price, whole, now, now + s.durationMillis());
        lots.put(lot.id(), lot);
        storage.insertLot(lot);
        plugin.send(p, "<#5FD08A>Готово! <#FFF1E2><item></#FFF1E2> ×" + Text.num(amount)
                        + " теперь на аукционе за <#FFD35A>" + Text.coins(price) + "</#FFD35A>"
                        + (amount > 1 ? (whole ? " — только целиком." : ", можно брать по частям (" + Text.unitCoins(lot.unitPrice()) + " за шт.).") : "."),
                Placeholder.component("item", itemName(sample)));
        plugin.sound(p, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.2f);
        plugin.refreshOpenMenus();
        return true;
    }

    // ---------- покупка ----------

    public enum BuyResult { OK, GONE, OWN, NOT_ENOUGH_LEFT, NO_MONEY, NO_SPACE, ECONOMY_ERROR }

    /** Сколько максимум этот игрок может взять из лота: наличие, деньги и место в инвентаре. */
    public int maxBuyable(Player p, Lot lot) {
        double balance = plugin.economy().balance(p);
        int bySpace = Inventories.space(p, lot.sample());
        int cap = Math.min(lot.amount(), bySpace);
        if (lot.whole()) {
            return cap >= lot.amount() && balance >= lot.totalPrice() ? lot.amount() : 0;
        }
        // costOf растёт с количеством — ищем наибольшее, что по карману
        int lo = 0;
        int hi = cap;
        while (lo < hi) {
            int mid = (lo + hi + 1) >>> 1;
            if (lot.costOf(mid) <= balance) {
                lo = mid;
            } else {
                hi = mid - 1;
            }
        }
        return lo;
    }

    public BuyResult buy(Player buyer, long lotId, int qty) {
        Lot lot = lot(lotId);
        if (lot == null) {
            return BuyResult.GONE;
        }
        if (lot.seller().equals(buyer.getUniqueId())) {
            return BuyResult.OWN;
        }
        if (qty < lot.minQty() || qty > lot.amount()) {
            return BuyResult.NOT_ENOUGH_LEFT;
        }
        if (!plugin.economy().ready()) {
            return BuyResult.ECONOMY_ERROR;
        }
        long total = lot.costOf(qty);
        if (!plugin.economy().has(buyer, total)) {
            return BuyResult.NO_MONEY;
        }
        ItemStack sample = lot.sample();
        if (Inventories.space(buyer, sample) < qty) {
            return BuyResult.NO_SPACE;
        }
        if (!plugin.economy().withdraw(buyer, total, "аукцион: покупка лота " + lot.id())) {
            return BuyResult.ECONOMY_ERROR;
        }
        long tax = (long) Math.floor(total * cfg().saleTaxPercent() / 100.0);
        long income = total - tax;
        OfflinePlayer seller = Bukkit.getOfflinePlayer(lot.seller());
        if (!plugin.economy().deposit(seller, income, "аукцион: продажа лота " + lot.id())) {
            // продавцу не начислилось — возвращаем деньги покупателю, лот не трогаем
            plugin.economy().deposit(buyer, total, "аукцион: возврат за лот " + lot.id());
            plugin.getLogger().warning("Не удалось начислить " + income + " продавцу " + lot.sellerName() + ", покупка отменена");
            return BuyResult.ECONOMY_ERROR;
        }

        lot.take(qty);
        if (lot.amount() == 0) {
            lots.remove(lot.id());
            storage.deleteLot(lot.id());
        } else {
            storage.updateLotAmount(lot.id(), lot.amount(), lot.totalPrice());
        }
        int notFit = Inventories.give(buyer, sample, qty);
        if (notFit > 0) {
            // на всякий случай: что не влезло — на склад покупателю, ничего не пропадёт
            store(buyer.getUniqueId(), sample, notFit, StoredItem.Reason.UNDELIVERED);
            plugin.send(buyer, "<#FFC46B>Не всё влезло в инвентарь: " + Text.pieces(notFit) + " ждут тебя в «Просроченных».");
        }
        storage.logSale(lot.id(), lot.seller(), buyer.getUniqueId(), buyer.getName(), sample.getType().name(), qty, total, tax);
        CoreLink.stat(lot.seller(), "auction.sold", qty);
        CoreLink.stat(lot.seller(), "auction.earned", income);
        CoreLink.stat(buyer.getUniqueId(), "auction.bought", qty);

        Component name = itemName(sample);
        plugin.send(buyer, "<#5FD08A>Куплено: <#FFF1E2><item></#FFF1E2> ×" + Text.num(qty)
                        + " за <#FFD35A>" + Text.coins(total) + "</#FFD35A>. Приятной игры!",
                Placeholder.component("item", name));
        plugin.sound(buyer, Sound.ENTITY_PLAYER_LEVELUP, 1.6f);

        String note = "<#5FD08A>Продано: <#FFF1E2>" + mm(name) + "</#FFF1E2> ×" + Text.num(qty)
                + " игроку <#FFC46B>" + buyer.getName() + "</#FFC46B> — <#FFD35A>+" + Text.coins(income) + "</#FFD35A>"
                + (tax > 0 ? " <#7C6C90>(налог " + Text.num(tax) + ")" : "");
        Player online = seller.getPlayer();
        if (online != null && online.isOnline()) {
            plugin.send(online, note);
            plugin.sound(online, Sound.BLOCK_NOTE_BLOCK_CHIME, 1.4f);
        } else {
            storage.addNotice(lot.seller(), note);
        }
        plugin.refreshOpenMenus();
        return BuyResult.OK;
    }

    // ---------- снятие, склад, просрочка ----------

    /** Снять свой лот: сразу в инвентарь, а что не влезло — в «Просроченные». */
    public boolean cancel(Player p, long lotId, boolean admin) {
        Lot lot = lots.get(lotId);
        if (lot == null) {
            return false;
        }
        if (!admin && !lot.seller().equals(p.getUniqueId())) {
            return false;
        }
        lots.remove(lot.id());
        storage.deleteLot(lot.id());
        ItemStack sample = lot.sample();
        if (admin && !lot.seller().equals(p.getUniqueId())) {
            store(lot.seller(), sample, lot.amount(), StoredItem.Reason.REMOVED_BY_ADMIN);
            plugin.send(p, "<#FFC46B>Лот #" + lot.id() + " игрока " + lot.sellerName() + " снят и вернётся ему в «Просроченные».");
            Player owner = Bukkit.getPlayer(lot.seller());
            String note = "<#FFC46B>Администратор снял твой лот <#FFF1E2>" + mm(itemName(sample))
                    + "</#FFF1E2>. Забери его в «Просроченных».";
            if (owner != null) {
                plugin.send(owner, note);
            } else {
                storage.addNotice(lot.seller(), note);
            }
        } else {
            int fit = Math.min(lot.amount(), Inventories.space(p, sample));
            int notFit = lot.amount() - fit;
            if (fit > 0) {
                notFit += Inventories.give(p, sample, fit);
            }
            if (notFit > 0) {
                store(p.getUniqueId(), sample, notFit, StoredItem.Reason.CANCELLED);
                plugin.send(p, "<#FFC46B>Лот снят. В инвентарь не влезло " + Text.pieces(notFit) + " — они в «Просроченных».");
            } else {
                plugin.send(p, "<#5FD08A>Лот снят, предметы вернулись в инвентарь.");
            }
        }
        plugin.sound(p, Sound.ITEM_BUNDLE_REMOVE_ONE, 1f);
        plugin.refreshOpenMenus();
        return true;
    }

    private void store(UUID owner, ItemStack sample, int amount, StoredItem.Reason reason) {
        // докладываем в уже лежащую такую же стопку, чтобы склад не дробился
        for (StoredItem s : stored.values()) {
            if (s.owner().equals(owner) && s.sample().isSimilar(sample) && s.reason() == reason) {
                StoredItem merged = new StoredItem(s.id(), owner, sample, s.amount() + amount, reason, System.currentTimeMillis());
                stored.put(s.id(), merged);
                storage.insertStored(merged);
                return;
            }
        }
        StoredItem item = new StoredItem(nextStoredId++, owner, sample, amount, reason, System.currentTimeMillis());
        stored.put(item.id(), item);
        storage.insertStored(item);
    }

    /** Забрать со склада сколько влезет. Возвращает, сколько выдано. */
    public int claim(Player p, long storedId) {
        StoredItem s = stored.get(storedId);
        if (s == null || !s.owner().equals(p.getUniqueId())) {
            return 0;
        }
        ItemStack sample = s.sample();
        int fit = Math.min(s.amount(), Inventories.space(p, sample));
        if (fit <= 0) {
            return 0;
        }
        int notFit = Inventories.give(p, sample, fit);
        int given = fit - notFit;
        if (given <= 0) {
            return 0;
        }
        s.take(given);
        if (s.amount() == 0) {
            stored.remove(s.id());
            storage.deleteStored(s.id());
        } else {
            storage.updateStoredAmount(s.id(), s.amount());
        }
        return given;
    }

    /** Раз в ~20 секунд: истёкшие лоты уходят продавцам в «Просроченные». */
    public void expireTick() {
        long now = System.currentTimeMillis();
        List<Lot> expired = new ArrayList<>();
        for (Lot l : lots.values()) {
            if (l.expired(now)) {
                expired.add(l);
            }
        }
        if (expired.isEmpty()) {
            return;
        }
        for (Lot l : expired) {
            lots.remove(l.id());
            storage.deleteLot(l.id());
            ItemStack sample = l.sample();
            store(l.seller(), sample, l.amount(), StoredItem.Reason.EXPIRED);
            String note = "<#FFC46B>Время лота вышло: <#FFF1E2>" + mm(itemName(sample)) + "</#FFF1E2> ×"
                    + Text.num(l.amount()) + " ждёт тебя в <click:run_command:'/аукцион просроченные'><#5FD08A><u>«Просроченных»</u></click>.";
            Player owner = Bukkit.getPlayer(l.seller());
            if (owner != null) {
                plugin.send(owner, note);
            } else {
                storage.addNotice(l.seller(), note);
            }
        }
        plugin.refreshOpenMenus();
    }

    /** Вайп сезона: всё с аукциона и склада удаляется (мир всё равно новый). */
    public void wipe() {
        lots.clear();
        stored.clear();
        storage.wipe();
        plugin.refreshOpenMenus();
    }

    // ---------- вспомогательное ----------

    public static Component itemName(ItemStack item) {
        return item.effectiveName();
    }

    /** Название в MiniMessage: ванильные имена остаются переводимыми (<lang:...>), чужой текст экранируется. */
    private static String mm(Component c) {
        return Text.MM.serialize(c);
    }
}
