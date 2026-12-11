package fun.arbuzikland.auction.service;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

/** Счёт, выдача и изъятие предметов из основного инвентаря игрока (36 ячеек, без брони). */
public final class Inventories {

    private Inventories() {}

    private static boolean empty(ItemStack s) {
        return s == null || s.getType() == Material.AIR || s.getAmount() <= 0;
    }

    /** Сколько таких предметов у игрока. */
    public static int count(Player p, ItemStack sample) {
        int n = 0;
        for (ItemStack s : p.getInventory().getStorageContents()) {
            if (!empty(s) && s.isSimilar(sample)) {
                n += s.getAmount();
            }
        }
        return n;
    }

    /** Сколько таких предметов ещё влезет. */
    public static int space(Player p, ItemStack sample) {
        int max = sample.getMaxStackSize();
        int n = 0;
        for (ItemStack s : p.getInventory().getStorageContents()) {
            if (empty(s)) {
                n += max;
            } else if (s.isSimilar(sample)) {
                n += Math.max(0, max - s.getAmount());
            }
        }
        return n;
    }

    /** Забрать ровно n штук; если столько нет — ничего не трогает и возвращает false. */
    public static boolean remove(Player p, ItemStack sample, int n) {
        if (count(p, sample) < n) {
            return false;
        }
        PlayerInventory inv = p.getInventory();
        ItemStack[] contents = inv.getStorageContents();
        int left = n;
        // сначала из неполных стаков, чтобы инвентарь оставался аккуратным
        for (int pass = 0; pass < 2 && left > 0; pass++) {
            for (int i = 0; i < contents.length && left > 0; i++) {
                ItemStack s = contents[i];
                if (empty(s) || !s.isSimilar(sample)) {
                    continue;
                }
                boolean full = s.getAmount() >= s.getMaxStackSize();
                if (pass == 0 && full) {
                    continue;
                }
                int take = Math.min(left, s.getAmount());
                left -= take;
                if (take == s.getAmount()) {
                    contents[i] = null;
                } else {
                    s.setAmount(s.getAmount() - take);
                }
            }
        }
        inv.setStorageContents(contents);
        return true;
    }

    /** Выдать n штук. Возвращает, сколько НЕ влезло (обычно 0: место проверяется заранее). */
    public static int give(Player p, ItemStack sample, int n) {
        int max = sample.getMaxStackSize();
        int left = n;
        while (left > 0) {
            int part = Math.min(max, left);
            ItemStack stack = sample.asQuantity(part);
            var rest = p.getInventory().addItem(stack);
            int notFit = rest.values().stream().mapToInt(ItemStack::getAmount).sum();
            left -= part - notFit;
            if (notFit > 0) {
                break;
            }
        }
        return left;
    }
}
