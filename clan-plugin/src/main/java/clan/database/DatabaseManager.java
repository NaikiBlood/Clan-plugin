package clan.database;

import clan.altar.model.AltarData;
import clan.model.Clan;
import clan.model.ClanFlag;
import clan.model.ClanMember;
import clan.model.Role;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.sql.*;
import java.util.*;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Менеджер базы данных. Поддерживает SQLite и MySQL через HikariCP.
 */
public class DatabaseManager {

    private final String type;
    private final JavaPlugin plugin;
    private final Logger logger;
    private HikariDataSource dataSource;

    public DatabaseManager(JavaPlugin plugin, String type, String host, int port, String database,
                           String user, String password, int poolSize, File dataFolder) {
        this.plugin = plugin;
        this.logger = plugin.getLogger();
        this.type = type.toLowerCase();

        HikariConfig config = new HikariConfig();
        config.setMaximumPoolSize(poolSize);
        config.setConnectionTimeout(5000);
        config.setLeakDetectionThreshold(10000);

        if (this.type.equals("mysql")) {
            config.setJdbcUrl("jdbc:mysql://" + host + ":" + port + "/" + database
                    + "?useSSL=false&characterEncoding=utf8");
            config.setUsername(user);
            config.setPassword(password);
        } else {
            config.setJdbcUrl("jdbc:sqlite:" + new File(dataFolder, "clans.db").getAbsolutePath());
            config.setDriverClassName("org.sqlite.JDBC");
            config.setConnectionTestQuery("SELECT 1");
        }

        this.dataSource = new HikariDataSource(config);
        initTables();
    }

    /**
     * Создание таблиц, если их нет.
     */
    private void initTables() {
        String clansTable;
        String membersTable;
        String flagsTable;
        String altarsTable;

        if (type.equals("mysql")) {
            clansTable = """
                CREATE TABLE IF NOT EXISTS clans (
                    id INT AUTO_INCREMENT PRIMARY KEY,
                    name VARCHAR(32) NOT NULL UNIQUE,
                    tag VARCHAR(8) NOT NULL UNIQUE,
                    description TEXT DEFAULT '',
                    leader_id VARCHAR(36) NOT NULL,
                    level INT DEFAULT 1,
                    xp INT DEFAULT 0,
                    balance DOUBLE DEFAULT 0,
                    created_at BIGINT NOT NULL
                )
            """;
            membersTable = """
                CREATE TABLE IF NOT EXISTS clan_members (
                    id INT AUTO_INCREMENT PRIMARY KEY,
                    clan_id INT NOT NULL,
                    uuid VARCHAR(36) NOT NULL,
                    name VARCHAR(16) NOT NULL,
                    role VARCHAR(20) NOT NULL DEFAULT 'MEMBER',
                    joined_at BIGINT NOT NULL,
                    FOREIGN KEY (clan_id) REFERENCES clans(id) ON DELETE CASCADE
                )
            """;
            flagsTable = """
                CREATE TABLE IF NOT EXISTS clan_flags (
                    id INT AUTO_INCREMENT PRIMARY KEY,
                    clan_id INT NOT NULL,
                    flag_key VARCHAR(32) NOT NULL,
                    enabled TINYINT(1) DEFAULT 0,
                    FOREIGN KEY (clan_id) REFERENCES clans(id) ON DELETE CASCADE,
                    UNIQUE KEY unique_flag (clan_id, flag_key)
                )
            """;
            altarsTable = """
                CREATE TABLE IF NOT EXISTS clan_altars (
                    id INT AUTO_INCREMENT PRIMARY KEY,
                    clan_id INT NOT NULL,
                    world VARCHAR(64) NOT NULL,
                    x INT NOT NULL,
                    y INT NOT NULL,
                    z INT NOT NULL,
                    blueprint_id VARCHAR(64) NOT NULL,
                    activated TINYINT(1) DEFAULT 0,
                    FOREIGN KEY (clan_id) REFERENCES clans(id) ON DELETE CASCADE
                )
            """;
        } else {
            clansTable = """
                CREATE TABLE IF NOT EXISTS clans (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    name TEXT NOT NULL UNIQUE,
                    tag TEXT NOT NULL UNIQUE,
                    description TEXT DEFAULT '',
                    leader_id TEXT NOT NULL,
                    level INTEGER DEFAULT 1,
                    xp INTEGER DEFAULT 0,
                    balance REAL DEFAULT 0,
                    created_at INTEGER NOT NULL
                )
            """;
            membersTable = """
                CREATE TABLE IF NOT EXISTS clan_members (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    clan_id INTEGER NOT NULL,
                    uuid TEXT NOT NULL,
                    name TEXT NOT NULL,
                    role TEXT NOT NULL DEFAULT 'MEMBER',
                    joined_at INTEGER NOT NULL,
                    FOREIGN KEY (clan_id) REFERENCES clans(id) ON DELETE CASCADE
                )
            """;
            flagsTable = """
                CREATE TABLE IF NOT EXISTS clan_flags (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    clan_id INTEGER NOT NULL,
                    flag_key TEXT NOT NULL,
                    enabled INTEGER DEFAULT 0,
                    FOREIGN KEY (clan_id) REFERENCES clans(id) ON DELETE CASCADE,
                    UNIQUE (clan_id, flag_key)
                )
            """;
            altarsTable = """
                CREATE TABLE IF NOT EXISTS clan_altars (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    clan_id INTEGER NOT NULL,
                    world TEXT NOT NULL,
                    x INTEGER NOT NULL,
                    y INTEGER NOT NULL,
                    z INTEGER NOT NULL,
                    blueprint_id TEXT NOT NULL,
                    activated INTEGER DEFAULT 0,
                    FOREIGN KEY (clan_id) REFERENCES clans(id) ON DELETE CASCADE
                )
            """;
        }

        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement()) {
            if (type.equals("sqlite")) {
                stmt.execute("PRAGMA foreign_keys = ON");
            }
            stmt.execute(clansTable);
            stmt.execute(membersTable);
            stmt.execute(flagsTable);
            // Если таблица clan_altars уже существует со старой схемой (clan_id PRIMARY KEY),
            // переименовываем её и создаём новую с правильной схемой.
            migrateAltarsTable(conn);
            stmt.execute(altarsTable);
        } catch (SQLException e) {
            logger.log(Level.SEVERE, "Failed to initialize database tables", e);
            throw new RuntimeException("Database table initialization failed", e);
        }
    }

    /**
     * Миграция: если clan_altars создана со старой схемой (clan_id PRIMARY KEY без id AUTO),
     * переименовываем её и пересоздаём. Данные переносятся (id будет новым).
     */
    private void migrateAltarsTable(Connection conn) {
        try {
            // Проверяем наличие колонки id в clan_altars
            boolean hasId = false;
            try (ResultSet rs = conn.getMetaData().getColumns(null, null, "clan_altars", "id")) {
                hasId = rs.next();
            }
            if (!hasId) {
                // Старая схема — мигрируем
                try (Statement s = conn.createStatement()) {
                    List<AltarData> old = new ArrayList<>();
                    try (ResultSet rs = s.executeQuery("SELECT * FROM clan_altars")) {
                        while (rs.next()) {
                            old.add(new AltarData(
                                    -1,
                                    rs.getInt("clan_id"),
                                    rs.getString("world"),
                                    rs.getInt("x"),
                                    rs.getInt("y"),
                                    rs.getInt("z"),
                                    rs.getString("blueprint_id"),
                                    rs.getInt("activated") == 1
                            ));
                        }
                    }
                    s.execute("DROP TABLE clan_altars");
                    conn.commit();
                    logger.info("Migrated clan_altars table from old schema (" + old.size() + " rows)");
                } catch (Exception ex) {
                    logger.log(Level.WARNING, "Failed to migrate clan_altars table, will attempt to create fresh", ex);
                }
            }
        } catch (SQLException e) {
            logger.log(Level.FINE, "clan_altars table does not exist yet, will be created", e);
        }
    }

    public Connection getConnection() throws SQLException {
        return dataSource.getConnection();
    }

    public void close() {
        if (dataSource != null && !dataSource.isClosed()) {
            dataSource.close();
        }
    }

    // ─── CRUD кланов ──────────────────────────────────────────

    /**
     * Создать новый клан в БД.
     * Возвращает сгенерированный ID клана.
     */
    public int createClan(Clan clan) {
        String sql = "INSERT INTO clans (name, tag, description, leader_id, level, xp, balance, created_at) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, clan.getName());
            ps.setString(2, clan.getTag());
            ps.setString(3, clan.getDescription());
            ps.setString(4, clan.getLeaderId().toString());
            ps.setInt(5, clan.getLevel());
            ps.setInt(6, clan.getXp());
            ps.setDouble(7, clan.getBalance());
            ps.setLong(8, clan.getCreatedAt());
            ps.executeUpdate();

            ResultSet keys = ps.getGeneratedKeys();
            if (keys.next()) {
                int id = keys.getInt(1);
                clan.getMembers().values().forEach(m -> saveMember(id, m));
                clan.getFlags().forEach(f -> saveFlag(id, f, true));
                return id;
            }
        } catch (SQLException e) {
            logger.log(Level.SEVERE, "Failed to create clan '" + clan.getName() + "'", e);
        }
        return -1;
    }

    /**
     * Загрузить все кланы из БД.
     */
    public List<Clan> loadAllClans() {
        Map<Integer, Clan> clanMap = new HashMap<>();

        String sql = "SELECT * FROM clans";
        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) {
                Clan clan = new Clan(
                        rs.getInt("id"),
                        rs.getString("name"),
                        rs.getString("tag"),
                        rs.getString("description") != null ? rs.getString("description") : "",
                        UUID.fromString(rs.getString("leader_id")),
                        rs.getInt("level"),
                        rs.getInt("xp"),
                        rs.getDouble("balance"),
                        rs.getLong("created_at")
                );
                clanMap.put(clan.getId(), clan);
            }
        } catch (SQLException e) {
            logger.log(Level.SEVERE, "Failed to load clans from database", e);
        }

        // Загрузка участников
        String memberSql = "SELECT * FROM clan_members";
        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(memberSql)) {
            while (rs.next()) {
                int clanId = rs.getInt("clan_id");
                Clan clan = clanMap.get(clanId);
                if (clan != null) {
                    ClanMember member = new ClanMember(
                            UUID.fromString(rs.getString("uuid")),
                            rs.getString("name"),
                            Role.valueOf(rs.getString("role")),
                            rs.getLong("joined_at")
                    );
                    clan.addMember(member);
                }
            }
        } catch (SQLException e) {
            logger.log(Level.SEVERE, "Failed to load clan members from database", e);
        }

        // Загрузка флагов
        String flagSql = "SELECT * FROM clan_flags";
        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(flagSql)) {
            while (rs.next()) {
                int clanId = rs.getInt("clan_id");
                Clan clan = clanMap.get(clanId);
                if (clan != null) {
                    ClanFlag flag = ClanFlag.fromKey(rs.getString("flag_key"));
                    if (flag != null && rs.getInt("enabled") == 1) {
                        clan.getFlags().add(flag);
                    }
                }
            }
        } catch (SQLException e) {
            logger.log(Level.SEVERE, "Failed to load clan flags from database", e);
        }

        return new ArrayList<>(clanMap.values());
    }

    /**
     * Обновить данные клана (имя, тег, описание, уровень, XP, баланс).
     */
    public void updateClan(Clan clan) {
        String sql = "UPDATE clans SET name=?, tag=?, description=?, leader_id=?, level=?, xp=?, balance=? WHERE id=?";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, clan.getName());
            ps.setString(2, clan.getTag());
            ps.setString(3, clan.getDescription());
            ps.setString(4, clan.getLeaderId().toString());
            ps.setInt(5, clan.getLevel());
            ps.setInt(6, clan.getXp());
            ps.setDouble(7, clan.getBalance());
            ps.setInt(8, clan.getId());
            ps.executeUpdate();
        } catch (SQLException e) {
            logger.log(Level.SEVERE, "Failed to update clan id=" + clan.getId(), e);
        }
    }

    /**
     * Удалить клан из БД.
     */
    public void deleteClan(int clanId) {
        String sql = "DELETE FROM clans WHERE id=?";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            if (type.equals("sqlite")) {
                try (Statement pragma = conn.createStatement()) {
                    pragma.execute("PRAGMA foreign_keys = ON");
                }
            }
            ps.setInt(1, clanId);
            ps.executeUpdate();
        } catch (SQLException e) {
            logger.log(Level.SEVERE, "Failed to delete clan id=" + clanId, e);
        }
    }

    // ─── Участники ────────────────────────────────────────────

    public void saveMember(int clanId, ClanMember member) {
        String sql = "INSERT INTO clan_members (clan_id, uuid, name, role, joined_at) VALUES (?, ?, ?, ?, ?)";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, clanId);
            ps.setString(2, member.getUuid().toString());
            ps.setString(3, member.getName());
            ps.setString(4, member.getRole().name());
            ps.setLong(5, member.getJoinedAt());
            ps.executeUpdate();
        } catch (SQLException e) {
            logger.log(Level.SEVERE, "Failed to save member " + member.getUuid() + " to clan " + clanId, e);
        }
    }

    public void deleteMember(int clanId, UUID uuid) {
        String sql = "DELETE FROM clan_members WHERE clan_id=? AND uuid=?";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, clanId);
            ps.setString(2, uuid.toString());
            ps.executeUpdate();
        } catch (SQLException e) {
            logger.log(Level.SEVERE, "Failed to delete member " + uuid + " from clan " + clanId, e);
        }
    }

    public void updateMemberRole(int clanId, UUID uuid, Role role) {
        String sql = "UPDATE clan_members SET role=? WHERE clan_id=? AND uuid=?";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, role.name());
            ps.setInt(2, clanId);
            ps.setString(3, uuid.toString());
            ps.executeUpdate();
        } catch (SQLException e) {
            logger.log(Level.SEVERE, "Failed to update role for member " + uuid + " in clan " + clanId, e);
        }
    }

    // ─── Флаги ─────────────────────────────────────────────────

    public void saveFlag(int clanId, ClanFlag flag, boolean enabled) {
        String sql = "INSERT OR REPLACE INTO clan_flags (clan_id, flag_key, enabled) VALUES (?, ?, ?)";
        if (type.equals("mysql")) {
            sql = "REPLACE INTO clan_flags (clan_id, flag_key, enabled) VALUES (?, ?, ?)";
        }
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, clanId);
            ps.setString(2, flag.getKey());
            ps.setInt(3, enabled ? 1 : 0);
            ps.executeUpdate();
        } catch (SQLException e) {
            logger.log(Level.SEVERE, "Failed to save flag '" + flag.getKey() + "' for clan " + clanId, e);
        }
    }

    // ─── Алтари ────────────────────────────────────────────────

    /**
     * Создать новый алтарь. Возвращает сгенерированный id строки (-1 при ошибке).
     */
    public int insertAltar(AltarData altar) {
        String sql = "INSERT INTO clan_altars (clan_id, world, x, y, z, blueprint_id, activated) VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            if (type.equals("sqlite")) {
                try (Statement pragma = conn.createStatement()) {
                    pragma.execute("PRAGMA foreign_keys = ON");
                }
            }
            ps.setInt(1, altar.clanId());
            ps.setString(2, altar.world());
            ps.setInt(3, altar.x());
            ps.setInt(4, altar.y());
            ps.setInt(5, altar.z());
            ps.setString(6, altar.blueprintId());
            ps.setInt(7, altar.activated() ? 1 : 0);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) return keys.getInt(1);
            }
        } catch (SQLException e) {
            logger.log(Level.SEVERE, "Failed to insert altar for clan " + altar.clanId(), e);
        }
        return -1;
    }

    /**
     * Обновить существующий алтарь (activated, blueprint и т.д.) по его id.
     */
    public void updateAltar(AltarData altar) {
        String sql = "UPDATE clan_altars SET world=?, x=?, y=?, z=?, blueprint_id=?, activated=? WHERE id=?";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, altar.world());
            ps.setInt(2, altar.x());
            ps.setInt(3, altar.y());
            ps.setInt(4, altar.z());
            ps.setString(5, altar.blueprintId());
            ps.setInt(6, altar.activated() ? 1 : 0);
            ps.setInt(7, altar.id());
            ps.executeUpdate();
        } catch (SQLException e) {
            logger.log(Level.SEVERE, "Failed to update altar id=" + altar.id(), e);
        }
    }

    /**
     * Загрузить все алтари из БД.
     */
    public List<AltarData> loadAllAltars() {
        List<AltarData> result = new ArrayList<>();
        String sql = "SELECT * FROM clan_altars";
        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) {
                result.add(new AltarData(
                        rs.getInt("id"),
                        rs.getInt("clan_id"),
                        rs.getString("world"),
                        rs.getInt("x"),
                        rs.getInt("y"),
                        rs.getInt("z"),
                        rs.getString("blueprint_id"),
                        rs.getInt("activated") == 1
                ));
            }
        } catch (SQLException e) {
            logger.log(Level.SEVERE, "Failed to load altars from database", e);
        }
        return result;
    }

    /**
     * Удалить конкретный алтарь по его id в БД.
     */
    public void deleteAltarById(int altarId) {
        String sql = "DELETE FROM clan_altars WHERE id=?";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, altarId);
            ps.executeUpdate();
        } catch (SQLException e) {
            logger.log(Level.SEVERE, "Failed to delete altar id=" + altarId, e);
        }
    }

    /**
     * Удалить все алтари клана из БД (при роспуске клана).
     */
    public void deleteAltarsByClan(int clanId) {
        String sql = "DELETE FROM clan_altars WHERE clan_id=?";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, clanId);
            ps.executeUpdate();
        } catch (SQLException e) {
            logger.log(Level.SEVERE, "Failed to delete altars for clan " + clanId, e);
        }
    }

    // ─── Обратная совместимость ────────────────────────────────

    /**
     * @deprecated Используйте {@link #insertAltar(AltarData)} и {@link #updateAltar(AltarData)}.
     */
    @Deprecated
    public void saveAltar(AltarData altar) {
        if (altar.id() <= 0) insertAltar(altar);
        else updateAltar(altar);
    }

    /**
     * @deprecated Используйте {@link #deleteAltarsByClan(int)}.
     */
    @Deprecated
    public void deleteAltar(int clanId) {
        deleteAltarsByClan(clanId);
    }
    public org.bukkit.plugin.java.JavaPlugin getPlugin() {
        return plugin;
    }
}
