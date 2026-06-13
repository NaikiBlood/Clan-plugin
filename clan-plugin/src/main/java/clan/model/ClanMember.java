package clan.model;

import java.util.UUID;

/**
 * Модель участника клана.
 */
public class ClanMember {
    private final UUID uuid;
    private final String name;
    private Role role;
    private final long joinedAt;

    public ClanMember(UUID uuid, String name, Role role, long joinedAt) {
        this.uuid = uuid;
        this.name = name;
        this.role = role;
        this.joinedAt = joinedAt;
    }

    public UUID getUuid() {
        return uuid;
    }

    public String getName() {
        return name;
    }

    public Role getRole() {
        return role;
    }

    public void setRole(Role role) {
        this.role = role;
    }

    public long getJoinedAt() {
        return joinedAt;
    }
}
