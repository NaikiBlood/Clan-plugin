package clan.model;

/**
 * Роли участников клана.
 */
public enum Role {
    LEADER("Лидер", 100),
    CO_LEADER("Заместитель", 80),
    VETERAN("Ветеран", 50),
    MEMBER("Участник", 10);

    private final String displayName;
    private final int priority;

    Role(String displayName, int priority) {
        this.displayName = displayName;
        this.priority = priority;
    }

    public String getDisplayName() {
        return displayName;
    }

    public int getPriority() {
        return priority;
    }

    /**
     * Проверяет, имеет ли эта роль права выше или равные указанной.
     */
    public boolean hasAccess(Role required) {
        return this.priority >= required.priority;
    }

    /**
     * Повышение роли (возвращает следующую роль или null, если это лидер).
     */
    public Role promote() {
        return switch (this) {
            case MEMBER -> VETERAN;
            case VETERAN -> CO_LEADER;
            case CO_LEADER -> LEADER;
            case LEADER -> null;
        };
    }

    /**
     * Понижение роли (возвращает предыдущую или null, если это лидер).
     */
    public Role demote() {
        return switch (this) {
            case LEADER -> null;
            case CO_LEADER -> VETERAN;
            case VETERAN -> MEMBER;
            case MEMBER -> null;
        };
    }
}
