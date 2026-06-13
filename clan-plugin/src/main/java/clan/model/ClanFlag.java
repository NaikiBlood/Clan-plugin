package clan.model;

/**
 * Перечисление доступных кастомных флагов клана.
 * Каждый флаг включает ключ, отображаемое имя и описание.
 */
public enum ClanFlag {
    PVP("PVP"),
    FRIENDLY_FIRE("FRIENDLY_FIRE"),
    EXPLOSIONS("EXPLOSIONS"),
    MONSTER_SPAWNING("MONSTER_SPAWNING"),
    ANIMAL_SPAWNING("ANIMAL_SPAWNING");

    private final String key;

    ClanFlag(String key) {
        this.key = key;
    }

    public String getKey() {
        return key;
    }

    public static ClanFlag fromKey(String key) {
        for (ClanFlag flag : values()) {
            if (flag.key.equalsIgnoreCase(key)) {
                return flag;
            }
        }
        return null;
    }
}
