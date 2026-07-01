package clan.manager;

import clan.database.DatabaseManager;
import clan.model.Clan;
import clan.model.ClanFlag;
import clan.model.ClanMember;
import clan.model.Role;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.stream.Collectors;

/**
 * Главный менеджер кланов. Содержит всю бизнес-логику.
 */
public class ClanManager {

    private final DatabaseManager database;
    private final ConfigManager configManager;
    private final Map<Integer, Clan> clansById = new ConcurrentHashMap<>();
    private final Map<String, Clan> clansByName = new ConcurrentHashMap<>();
    private final Map<UUID, Clan> playerClanCache = new ConcurrentHashMap<>();
    private final Map<UUID, Clan> inviteCache = new ConcurrentHashMap<>();
    private final MiniMessage mm = MiniMessage.miniMessage();

    public ClanManager(DatabaseManager database, ConfigManager configManager) {
        this.database = database;
        this.configManager = configManager;
        loadAllClans();
    }

    /**
     * Загрузить все кланы из БД в кеш.
     */
    public void loadAllClans() {
        clansById.clear();
        clansByName.clear();
        playerClanCache.clear();

        List<Clan> clans = database.loadAllClans();
        for (Clan clan : clans) {
            clansById.put(clan.getId(), clan);
            clansByName.put(clan.getName().toLowerCase(), clan);
            for (UUID uuid : clan.getAllMemberUuids()) {
                playerClanCache.put(uuid, clan);
            }
        }
    }

    // ─── Создание / Удаление ──────────────────────────────────

    /**
     * Создать новый клан — сохраняет в БД и кеширует.
     */
    public Clan createClan(String name, String tag, Player leader) {
        if (clansByName.containsKey(name.toLowerCase())) {
            return null;
        }

        long now = System.currentTimeMillis();
        Clan clan = new Clan(-1, name, tag, "", leader.getUniqueId(), 1, 0, 0, now);

        ClanMember leaderMember = new ClanMember(leader.getUniqueId(), leader.getName(), Role.LEADER, now);
        clan.addMember(leaderMember);

        for (ConfigManager.FlagConfig fc : configManager.getAvailableFlags()) {
            ClanFlag flag = ClanFlag.fromKey(fc.key());
            if (flag != null && fc.defaultValue()) {
                clan.getFlags().add(flag);
            }
        }

        // Сохраняем в БД — database.createClan сам сохранит участников и флаги
        int id = database.createClan(clan);
        if (id == -1) return null;

        // Пересоздаём объект с реальным ID и тем же лидером
        Clan cached = new Clan(id, name, tag, "", leader.getUniqueId(), 1, 0, 0, now);
        cached.addMember(leaderMember);
        for (ClanFlag flag : clan.getFlags()) {
            cached.getFlags().add(flag);
        }

        clansById.put(id, cached);
        clansByName.put(name.toLowerCase(), cached);
        playerClanCache.put(leader.getUniqueId(), cached);

        return cached;
    }

    /**
     * Удалить клан.
     */
    public void deleteClan(Clan clan) {
        database.deleteClan(clan.getId());
        for (UUID uuid : clan.getAllMemberUuids()) {
            playerClanCache.remove(uuid);
        }
        clansById.remove(clan.getId());
        clansByName.remove(clan.getName().toLowerCase());
    }

    // ─── Поиск ─────────────────────────────────────────────────

    public Clan getClanById(int id) {
        return clansById.get(id);
    }

    public Clan getClanByName(String name) {
        return clansByName.get(name.toLowerCase());
    }

    public Clan getPlayerClan(UUID uuid) {
        return playerClanCache.get(uuid);
    }

    public boolean isInClan(UUID uuid) {
        return playerClanCache.containsKey(uuid);
    }

    public List<Clan> getAllClans() {
        return new ArrayList<>(clansById.values());
    }

    // ─── Управление участниками ───────────────────────────────

    /**
     * Пригласить игрока в клан.
     */
    public void invitePlayer(Clan clan, UUID inviter, UUID target) {
        inviteCache.put(target, clan);
    }

    /**
     * Принять приглашение.
     */
    public Clan acceptInvite(UUID playerUuid) {
        return inviteCache.remove(playerUuid);
    }

    /**
     * Присоединиться к клану по приглашению.
     */
    public boolean joinClan(Clan clan, Player player) {
        int maxMembers = configManager.getMaxMembersForLevel(clan.getLevel());
        if (clan.getMembers().size() >= maxMembers) {
            return false;
        }

        ClanMember member = new ClanMember(player.getUniqueId(), player.getName(), Role.MEMBER, System.currentTimeMillis());
        clan.addMember(member);
        database.saveMember(clan.getId(), member);
        playerClanCache.put(player.getUniqueId(), clan);
        return true;
    }

    /**
     * Кикнуть игрока из клана.
     */
    public void kickMember(Clan clan, UUID targetUuid) {
        ClanMember member = clan.getMember(targetUuid);
        if (member == null || member.getRole() == Role.LEADER) return;

        clan.removeMember(targetUuid);
        database.deleteMember(clan.getId(), targetUuid);
        playerClanCache.remove(targetUuid);
    }

    /**
     * Выйти из клана.
     */
    public void leaveClan(Clan clan, UUID playerUuid) {
        ClanMember member = clan.getMember(playerUuid);
        if (member == null || member.getRole() == Role.LEADER) return;

        clan.removeMember(playerUuid);
        database.deleteMember(clan.getId(), playerUuid);
        playerClanCache.remove(playerUuid);
    }

    /**
     * Повысить игрока.
     */
    public boolean promoteMember(Clan clan, UUID targetUuid) {
        ClanMember member = clan.getMember(targetUuid);
        if (member == null) return false;
        Role newRole = member.getRole().promote();
        if (newRole == null) return false;
        member.setRole(newRole);
        database.updateMemberRole(clan.getId(), targetUuid, newRole);
        return true;
    }

    /**
     * Понизить игрока.
     */
    public boolean demoteMember(Clan clan, UUID targetUuid) {
        ClanMember member = clan.getMember(targetUuid);
        if (member == null) return false;
        Role newRole = member.getRole().demote();
        if (newRole == null) return false;
        member.setRole(newRole);
        database.updateMemberRole(clan.getId(), targetUuid, newRole);
        return true;
    }

    // ─── XP и уровни ──────────────────────────────────────────

    /**
     * Добавить опыт клану.
     */
    public void addXp(Clan clan, int amount) {
        clan.addXp(amount);
        database.updateClan(clan);
    }

    /**
     * Попробовать повысить уровень клана.
     */
    public boolean tryLevelUp(Clan clan) {
        int nextLevel = clan.getLevel() + 1;
        ConfigManager.LevelConfig lc = configManager.getLevelConfig(nextLevel);
        if (lc == null) return false;

        if (clan.getXp() < lc.xpRequired()) return false;
        if (clan.getBalance() < lc.moneyRequired()) return false;

        clan.setXp(clan.getXp() - lc.xpRequired());
        clan.withdrawBalance(lc.moneyRequired());
        clan.setLevel(nextLevel);
        database.updateClan(clan);

        // Применить баффы ко всем онлайн-участникам
        applyBuffEffects(clan);

        return true;
    }

    /**
     * Принудительно установить уровень клана (админ).
     */
    public void setLevel(Clan clan, int level) {
        clan.setLevel(level);
        database.updateClan(clan);
        applyBuffEffects(clan);
    }

    /**
     * Принудительно установить XP (админ).
     */
    public void setXp(Clan clan, int xp) {
        clan.setXp(xp);
        database.updateClan(clan);
    }

    // ─── Баланс ───────────────────────────────────────────────

    /**
     * Пополнить баланс клана.
     */
    public void deposit(Clan clan, double amount) {
        clan.addBalance(amount);
        database.updateClan(clan);
    }

    /**
     * Списать сумму с баланса клана. Возвращает false, если средств не хватает.
     */
    public boolean withdraw(Clan clan, double amount) {
        if (!clan.withdrawBalance(amount)) return false;
        database.updateClan(clan);
        return true;
    }

    // ─── Флаги ─────────────────────────────────────────────────

    /**
     * Переключить флаг клана.
     */
    public void toggleFlag(Clan clan, ClanFlag flag) {
        boolean newState = !clan.isFlagEnabled(flag);
        clan.setFlag(flag, newState);
        database.saveFlag(clan.getId(), flag, newState);
    }

    /**
     * Получить флаги, включённые по умолчанию из конфига.
     */
    private Set<ClanFlag> flagsFromConfig() {
        Set<ClanFlag> result = EnumSet.noneOf(ClanFlag.class);
        for (ConfigManager.FlagConfig fc : configManager.getAvailableFlags()) {
            ClanFlag flag = ClanFlag.fromKey(fc.key());
            if (flag != null && fc.defaultValue()) {
                result.add(flag);
            }
        }
        return result;
    }

    // ─── Баффы ─────────────────────────────────────────────────

    /**
     * Применить эффекты баффов ко всем онлайн-участникам клана.
     */
    public void applyBuffEffects(Clan clan) {
        ConfigManager.LevelConfig lc = configManager.getLevelConfig(clan.getLevel());
        if (lc == null || lc.buffs() == null) return;

        for (String buff : lc.buffs()) {
            String[] parts = buff.split(":");
            if (parts.length != 2) continue;

            PotionEffectType effectType = PotionEffectType.getByName(parts[0]);
            if (effectType == null) {
                Bukkit.getLogger().warning("[ClanPlugin] Unknown potion effect type in buff config: " + parts[0]);
                continue;
            }

            int amplifier;
            try {
                amplifier = Integer.parseInt(parts[1]);
            } catch (NumberFormatException e) {
                Bukkit.getLogger().warning("[ClanPlugin] Invalid amplifier in buff config: " + buff);
                continue;
            }

            for (UUID uuid : clan.getAllMemberUuids()) {
                Player player = Bukkit.getPlayer(uuid);
                if (player != null && player.isOnline()) {
                    player.addPotionEffect(new PotionEffect(effectType, PotionEffect.INFINITE_DURATION, amplifier, false, false));
                }
            }
        }
    }

    /**
     * Снять баффы с игрока (при выходе из клана и т.д.).
     */
    public void removeBuffEffects(Player player) {
        for (ConfigManager.LevelConfig lc : configManager.getLevels().values()) {
            if (lc.buffs() == null) continue;
            for (String buff : lc.buffs()) {
                String[] parts = buff.split(":");
                if (parts.length != 2) continue;
                try {
                    PotionEffectType effectType = PotionEffectType.getByName(parts[0]);
                    if (effectType != null) {
                        player.removePotionEffect(effectType);
                    }
                } catch (Exception e) {
                    Bukkit.getLogger().log(Level.WARNING, "[ClanPlugin] Error removing buff '" + buff + "'", e);
                }
            }
        }
    }

    // ─── Чат ───────────────────────────────────────────────────

    /**
     * Отправить сообщение в клановый чат.
     */
    public void sendClanChatMessage(Clan clan, Player sender, String message) {
        Component msg = mm.deserialize("<italic:false>" + configManager.getMessage("clan-chat-format")
                .replace("{role}", sender.hasPermission("clan.admin") ? "<red>[Админ]" :
                        clan.getMember(sender.getUniqueId()) != null ?
                                clan.getMember(sender.getUniqueId()).getRole().getDisplayName() : "")
                .replace("{player}", sender.getName())
                .replace("{message}", message));

        for (UUID uuid : clan.getAllMemberUuids()) {
            Player player = Bukkit.getPlayer(uuid);
            if (player != null && player.isOnline()) {
                player.sendMessage(msg);
            }
        }
        Bukkit.getConsoleSender().sendMessage(msg);
    }

    // ─── Онлайн участники ─────────────────────────────────────

    /**
     * Получить список участников клана, которые сейчас онлайн.
     */
    public List<Player> getOnlineMembers(Clan clan) {
        return clan.getAllMemberUuids().stream()
                .map(Bukkit::getPlayer)
                .filter(Objects::nonNull)
                .filter(Player::isOnline)
                .collect(Collectors.toList());
    }

    /**
     * Получить количество участников онлайн.
     */
    public int getOnlineCount(Clan clan) {
        return (int) clan.getAllMemberUuids().stream()
                .map(Bukkit::getPlayer)
                .filter(Objects::nonNull)
                .filter(Player::isOnline)
                .count();
    }

    public clan.database.DatabaseManager getDatabase() {
        return database;
    }
}
