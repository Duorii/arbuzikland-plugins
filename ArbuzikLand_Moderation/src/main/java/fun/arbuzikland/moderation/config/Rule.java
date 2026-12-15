package fun.arbuzikland.moderation.config;

import java.util.List;

/**
 * Пункт правил сервера из config.yml (раздел rules).
 *
 * @param id          номер пункта, как в правилах: «1.3»
 * @param title       коротко: «Гриф»
 * @param description что именно запрещено (видно в подсказке)
 * @param type        чем наказывается: бан или мут
 * @param terms       сроки по нарастающей: 1-е нарушение — первый срок, 2-е — второй и т. д.
 * @param icon        значок в меню (модели arbuzik:moderation/rule_*)
 */
public record Rule(String id, String title, String description, PunishType type, List<Long> terms, String icon) {

    /** Какой срок предложить, если игрок уже {@code previous} раз наказан по этому пункту. */
    public long suggested(int previous) {
        if (terms.isEmpty()) {
            return 0;
        }
        return terms.get(Math.max(0, Math.min(previous, terms.size() - 1)));
    }

    public String label() {
        return id + " " + title;
    }
}
