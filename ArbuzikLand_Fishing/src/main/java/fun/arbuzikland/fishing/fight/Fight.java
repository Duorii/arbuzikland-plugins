package fun.arbuzikland.fishing.fight;

import fun.arbuzikland.fishing.fish.CaughtFish;
import fun.arbuzikland.fishing.rod.RodData;
import fun.arbuzikland.fishing.util.Settings;
import org.bukkit.entity.FishHook;
import org.bukkit.entity.Player;

import java.util.concurrent.ThreadLocalRandom;

/**
 * Подсечка. Шкала 0..1: зелёная зона тянется вниз, каждый ПКМ подбрасывает её вверх.
 * Рыба мечется по шкале. Пока рыба в зоне — шкала улова растёт, вне — падает.
 */
public final class Fight {

    public enum Result { RUNNING, CAUGHT, ESCAPED, TIMEOUT }

    final Player player;
    final FishHook hook;
    final CaughtFish fish;
    final RodData rod;
    final int rodSlot;

    final double zoneWidth;
    final double gain;
    final double loss;
    final double push;
    final double gravity;
    final int maxTicks;

    double zone;        // центр зоны
    double zoneVel;
    double fishPos;
    double fishTarget;
    int retarget;
    double progress;
    int ticks;
    int clicks;
    boolean inside;

    Fight(Player player, FishHook hook, CaughtFish fish, RodData rod, int rodSlot, Settings.Fight cfg, double zoneBonus,
          double hold, boolean calm) {
        this.player = player;
        this.hook = hook;
        this.fish = fish;
        this.rod = rod;
        this.rodSlot = rodSlot;
        this.zoneWidth = Math.min(0.6, cfg.zone() * (1 + zoneBonus));
        this.gain = cfg.gain();
        this.loss = cfg.loss() * fish.type().rarity().escape() * (1 - Math.max(0, Math.min(0.8, hold)));
        this.push = cfg.push();
        this.gravity = cfg.gravity() * (calm ? 0.7 : 1);
        this.maxTicks = cfg.maxSeconds() * 20;
        this.progress = cfg.startProgress();
        this.zone = zoneWidth / 2;
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        this.fishPos = rnd.nextDouble(0.3, 0.7);
        this.fishTarget = fishPos;
    }

    void click() {
        clicks++;
        zoneVel = Math.max(zoneVel, 0) + push;
    }

    Result tick() {
        ticks++;
        ThreadLocalRandom rnd = ThreadLocalRandom.current();

        // зона: тяжесть вниз, толчки вверх, мягкое затухание
        zoneVel -= gravity;
        zoneVel *= 0.93;
        zoneVel = Math.max(-0.06, Math.min(0.06, zoneVel));
        zone += zoneVel;
        double half = zoneWidth / 2;
        if (zone < half) {
            zone = half;
            zoneVel = Math.max(0, zoneVel) * -0.2;
        } else if (zone > 1 - half) {
            zone = 1 - half;
            zoneVel = Math.min(0, zoneVel) * -0.3;
        }

        // рыба: выбирает новую цель тем чаще, чем она реже
        double speed = fish.type().rarity().fishSpeed();
        if (--retarget <= 0) {
            int ord = fish.type().rarity().ordinal();
            retarget = rnd.nextInt(Math.max(6, 30 - ord * 5), Math.max(12, 60 - ord * 9));
            double jump = 0.15 + 0.12 * ord;
            fishTarget = Math.max(0.03, Math.min(0.97, fishPos + rnd.nextDouble(-jump, jump)));
            if (rnd.nextDouble() < 0.12 + 0.05 * ord) {
                fishTarget = rnd.nextDouble(0.03, 0.97); // рывок через всю шкалу
            }
        }
        double d = fishTarget - fishPos;
        fishPos += Math.signum(d) * Math.min(Math.abs(d), speed * rnd.nextDouble(0.6, 1.2));

        inside = Math.abs(fishPos - zone) <= half;
        progress += inside ? gain : -loss;
        if (progress >= 1) {
            progress = 1;
            return Result.CAUGHT;
        }
        if (progress <= 0) {
            progress = 0;
            return Result.ESCAPED;
        }
        if (ticks >= maxTicks) {
            return Result.TIMEOUT;
        }
        return Result.RUNNING;
    }
}
