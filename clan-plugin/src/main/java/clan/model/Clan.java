package clan.model;

import java.util.*;

/**
 * Модель клана, содержащая все данные о нём.
 */
public class Clan {
    private final int id;
    private String name;
    private String tag;
    private String description;
    private UUID leaderId;
    private int level;
    private int xp;
    private double balance;
    private final long createdAt;
    private final Map<UUID, ClanMember> members;
    private final Set<ClanFlag> flags;

    public Clan(int id, String name, String tag, String description, UUID leaderId,
                int level, int xp, double balance, long createdAt) {
        this.id = id;
        this.name = name;
        this.tag = tag;
        this.description = description;
        this.leaderId = leaderId;
        this.level = level;
        this.xp = xp;
        this.balance = balance;
        this.createdAt = createdAt;
        this.members = new LinkedHashMap<>();
        this.flags = EnumSet.noneOf(ClanFlag.class);
    }

    public int getId() { return id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getTag() { return tag; }
    public void setTag(String tag) { this.tag = tag; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public UUID getLeaderId() { return leaderId; }
    public void setLeaderId(UUID leaderId) { this.leaderId = leaderId; }
    public int getLevel() { return level; }
    public void setLevel(int level) { this.level = level; }
    public int getXp() { return xp; }
    public void setXp(int xp) { this.xp = xp; }
    public double getBalance() { return balance; }
    public void setBalance(double balance) { this.balance = balance; }
    public long getCreatedAt() { return createdAt; }
    public Map<UUID, ClanMember> getMembers() { return members; }
    public Set<ClanFlag> getFlags() { return flags; }

    public void addXp(int amount) {
        this.xp += amount;
    }

    public void addBalance(double amount) {
        this.balance += amount;
    }

    public boolean withdrawBalance(double amount) {
        if (this.balance >= amount) {
            this.balance -= amount;
            return true;
        }
        return false;
    }

    public void addMember(ClanMember member) {
        members.put(member.getUuid(), member);
    }

    public void removeMember(UUID uuid) {
        members.remove(uuid);
    }

    public ClanMember getMember(UUID uuid) {
        return members.get(uuid);
    }

    public boolean hasMember(UUID uuid) {
        return members.containsKey(uuid);
    }

    /**
     * Возвращает список UUID всех участников клана.
     */
    public List<UUID> getAllMemberUuids() {
        return new ArrayList<>(members.keySet());
    }

    /**
     * Проверяет, является ли игрок лидером клана.
     */
    public boolean isLeader(UUID uuid) {
        return leaderId.equals(uuid);
    }

    /**
     * Проверяет, имеет ли игрок указанную роль или выше.
     */
    public boolean hasRoleOrHigher(UUID uuid, Role required) {
        ClanMember member = members.get(uuid);
        return member != null && member.getRole().hasAccess(required);
    }

    /**
     * Устанавливает флаг клана.
     */
    public void setFlag(ClanFlag flag, boolean enabled) {
        if (enabled) {
            flags.add(flag);
        } else {
            flags.remove(flag);
        }
    }

    /**
     * Проверяет, включён ли флаг.
     */
    public boolean isFlagEnabled(ClanFlag flag) {
        return flags.contains(flag);
    }
}
