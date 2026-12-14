package fun.arbuzikland.claims;

import dev.espi.protectionstones.PSRegion;

/** Ссылка на приват, которую можно держать в меню и окошках: имя мира и id региона WorldGuard. */
record RegionRef(String world, String id) {
    static RegionRef of(PSRegion region) {
        return new RegionRef(region.getWorld().getName(), region.getId());
    }
}
