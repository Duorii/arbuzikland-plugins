package fun.arbuzikland.moderation.config;

/**
 * Роль персонала и её пределы (раздел roles в config.yml). Роль определяется правом {@code permission}
 * (LuckPerms-группы admin/moder/helper получают arbuzik.mod.admin/moder/helper).
 *
 * @param maxBan  самый долгий бан, который роль может выдать (0 — банить нельзя, -1 — хоть навсегда)
 * @param maxMute самый долгий мут
 * @param removeOthers может ли снимать наказания, выданные другими
 */
public record StaffRole(String id, String name, String permission, long maxBan, long maxMute, boolean removeOthers) {

    public long max(PunishType type) {
        return type == PunishType.BAN ? maxBan : maxMute;
    }
}
