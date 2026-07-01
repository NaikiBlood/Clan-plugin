package clan.manager;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.*;

public class ConfigManager {

    private final JavaPlugin plugin;
    private FileConfiguration config;

    private String dbType;
    private String mysqlHost;
    private int mysqlPort;
    private String mysqlDatabase;
    private String mysqlUser;
    private String mysqlPassword;
    private int mysqlPoolSize;

    private double createCost;
    private int maxLevel = 50;
    private int baseMembers = 5;
    private int membersPerLevel = 1;
    private long xpMultiplier = 80;
    private long moneyMultiplier = 500;

    private final Map<Integer, LevelConfig> levels = new LinkedHashMap<>();
    private final Map<Integer, List<String>> buffMap = new HashMap<>();
    private final Map<String, Integer> xpSources = new HashMap<>();
    private final List<FlagConfig> availableFlags = new ArrayList<>();
    private final Map<String, String> messages = new HashMap<>();

    public ConfigManager(JavaPlugin plugin) {
        this.plugin = plugin;
        plugin.saveDefaultConfig();
        reload();
    }

    public void reload() {
        plugin.reloadConfig();
        this.config = plugin.getConfig();
        loadDatabase();
        loadEconomy();
        loadLevelParams();
        loadBuffMap();
        generateLevels();
        loadXpSources();
        loadFlags();
        loadMessages();
    }

    private void loadDatabase() {
        ConfigurationSection db = config.getConfigurationSection("database");
        if (db == null) {
            dbType = "sqlite";
            return;
        }
        dbType = db.getString("type", "sqlite");
        mysqlHost = db.getString("mysql.host", "localhost");
        mysqlPort = db.getInt("mysql.port", 3306);
        mysqlDatabase = db.getString("mysql.database", "clans");
        mysqlUser = db.getString("mysql.user", "root");
        mysqlPassword = db.getString("mysql.password", "");
        mysqlPoolSize = db.getInt("mysql.pool-size", 10);
    }

    private void loadEconomy() {
        createCost = config.getDouble("economy.create-cost", 1000.0);
    }

    private void loadLevelParams() {
        ConfigurationSection sec = config.getConfigurationSection("levels");
        if (sec == null) return;
        maxLevel = sec.getInt("max-level", 50);
        baseMembers = sec.getInt("base-members", 5);
        membersPerLevel = sec.getInt("members-per-level", 1);
        xpMultiplier = sec.getLong("xp-multiplier", 80);
        moneyMultiplier = sec.getLong("money-multiplier", 500);
    }

    private void loadBuffMap() {
        buffMap.clear();
        ConfigurationSection sec = config.getConfigurationSection("levels.buffs");
        if (sec == null) return;
        for (String key : sec.getKeys(false)) {
            try {
                buffMap.put(Integer.parseInt(key), sec.getStringList(key));
            } catch (NumberFormatException e) {
                plugin.getLogger().warning("Invalid buff level key '" + key + "' in config — skipped");
            }
        }
    }

    /**
     * Генерирует 50 уровней по формулам из конфига.
     */
    private void generateLevels() {
        levels.clear();

        List<String> accumulated = new ArrayList<>();

        for (int lvl = 1; lvl <= maxLevel; lvl++) {
            int members = baseMembers + (lvl - 1) * membersPerLevel;
            long xp = (long) Math.pow(lvl, 2) * xpMultiplier;
            long money = (long) (Math.pow(lvl, 1.5) * moneyMultiplier);

            // Накапливаем баффы
            if (buffMap.containsKey(lvl)) {
                for (String b : buffMap.get(lvl)) {
                    if (!accumulated.contains(b)) accumulated.add(b);
                }
            }

            // Убираем дубликаты, сохраняя порядок
            List<String> buffs = new ArrayList<>(new LinkedHashSet<>(accumulated));

            levels.put(lvl, new LevelConfig(
                    Math.min(members, 100),
                    (int) Math.min(xp, Integer.MAX_VALUE),
                    Math.min(money, 1_000_000_000),
                    buffs
            ));
        }
    }

    private void loadXpSources() {
        xpSources.clear();
        ConfigurationSection section = config.getConfigurationSection("xp-sources");
        if (section == null) return;
        for (String key : section.getKeys(false)) {
            xpSources.put(key, section.getInt(key));
        }
    }

    private void loadFlags() {
        availableFlags.clear();
        ConfigurationSection section = config.getConfigurationSection("flags.available");
        if (section == null) return;
        for (String key : section.getKeys(false)) {
            ConfigurationSection flag = section.getConfigurationSection(key);
            if (flag == null) continue;
            availableFlags.add(new FlagConfig(
                    flag.getString("key"),
                    flag.getString("name"),
                    flag.getString("description"),
                    flag.getBoolean("default")
            ));
        }
    }

    private void loadMessages() {
        messages.clear();
        ConfigurationSection section = config.getConfigurationSection("messages");
        if (section == null) return;
        for (String key : section.getKeys(false)) {
            messages.put(key, section.getString(key, ""));
        }
    }

    // ─── Геттеры ──────────────────────────────────────────────

    public String getDbType() { return dbType; }
    public String getMysqlHost() { return mysqlHost; }
    public int getMysqlPort() { return mysqlPort; }
    public String getMysqlDatabase() { return mysqlDatabase; }
    public String getMysqlUser() { return mysqlUser; }
    public String getMysqlPassword() { return mysqlPassword; }
    public int getMysqlPoolSize() { return mysqlPoolSize; }
    public double getCreateCost() { return createCost; }
    public Map<Integer, LevelConfig> getLevels() { return levels; }
    public Map<String, Integer> getXpSources() { return xpSources; }
    public List<FlagConfig> getAvailableFlags() { return availableFlags; }
    public String getMessage(String key) { return messages.getOrDefault(key, "<red>Сообщение не найдено: " + key); }
    public String getPrefix() { return messages.getOrDefault("prefix", ""); }

    public int getMaxMembersForLevel(int level) {
        LevelConfig lvl = levels.get(level);
        return lvl != null ? lvl.maxMembers() : baseMembers;
    }

    public LevelConfig getLevelConfig(int level) {
        return levels.get(level);
    }

    public int getMaxLevel() {
        return maxLevel;
    }

    public record LevelConfig(int maxMembers, int xpRequired, double moneyRequired, List<String> buffs) {}

    public record FlagConfig(String key, String name, String description, boolean defaultValue) {}
}
