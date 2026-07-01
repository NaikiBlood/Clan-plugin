package clan;

import clan.altar.AltarManager;
import clan.command.ClanCommand;
import clan.database.DatabaseManager;
import clan.gui.GUIClickListener;
import clan.integration.VaultHook;
import clan.listener.ChatListener;
import clan.listener.PlayerConnectionListener;
import clan.listener.XPGainListener;
import clan.manager.ClanManager;
import clan.manager.ConfigManager;
import clan.placeholder.ClanPlaceholderExpansion;
import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Главный класс плагина ClanPlugin.
 * Продвинутая система кланов для Paper 1.21.4.
 */
public class ClanPlugin extends JavaPlugin {

    private ConfigManager configManager;
    private DatabaseManager databaseManager;
    private ClanManager clanManager;
    private VaultHook vaultHook;
    private AltarManager altarManager;

    @Override
    public void onEnable() {
        long start = System.currentTimeMillis();
        getLogger().info("Загрузка ClanPlugin...");

        // Конфигурация
        this.configManager = new ConfigManager(this);

        // База данных
        if (!setupDatabase()) {
            getLogger().severe("Не удалось подключиться к БД. ClanPlugin отключается.");
            Bukkit.getPluginManager().disablePlugin(this);
            return;
        }

        // Vault
        this.vaultHook = new VaultHook();
        if (vaultHook.setup()) {
            getLogger().info("Vault успешно подключён");
        } else {
            getLogger().warning("Vault не найден. Экономика отключена");
        }

        // Менеджер кланов
        this.clanManager = new ClanManager(databaseManager, configManager);
        getLogger().info("Загружено кланов: " + clanManager.getAllClans().size());

        // Алтари клана
        this.altarManager = new AltarManager(this, clanManager, configManager);
        altarManager.enable();

        // Команды
        ClanCommand clanCommand = new ClanCommand(clanManager, configManager, vaultHook, altarManager);
        getCommand("clan").setExecutor(clanCommand);
        getCommand("clan").setTabCompleter(clanCommand);

        // Слушатели
        Bukkit.getPluginManager().registerEvents(new GUIClickListener(clanManager, configManager, vaultHook, altarManager), this);
        Bukkit.getPluginManager().registerEvents(new clan.altar.AltarBuildListener(altarManager, clanManager, configManager), this);
        Bukkit.getPluginManager().registerEvents(new ChatListener(clanManager), this);
        Bukkit.getPluginManager().registerEvents(new XPGainListener(clanManager, configManager), this);
        Bukkit.getPluginManager().registerEvents(new PlayerConnectionListener(clanManager), this);

        // PlaceholderAPI
        if (Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null) {
            new ClanPlaceholderExpansion(clanManager).register();
            getLogger().info("PlaceholderAPI интеграция включена");
        } else {
            getLogger().info("PlaceholderAPI не найден. Плейсхолдеры отключены");
        }

        getLogger().info("ClanPlugin загружен за " + (System.currentTimeMillis() - start) + "ms");
    }

    @Override
    public void onDisable() {
        if (altarManager != null) {
            altarManager.disable();
        }
        if (databaseManager != null) {
            databaseManager.close();
        }
        getLogger().info("ClanPlugin выключен");
    }

    /**
     * Настройка подключения к БД (SQLite или MySQL).
     * @return true если подключение успешно, false при ошибке
     */
    private boolean setupDatabase() {
        String type = configManager.getDbType();

        try {
            if (type != null && type.equalsIgnoreCase("mysql")) {
                databaseManager = new DatabaseManager(
                        this,
                        "mysql",
                        configManager.getMysqlHost(),
                        configManager.getMysqlPort(),
                        configManager.getMysqlDatabase(),
                        configManager.getMysqlUser(),
                        configManager.getMysqlPassword(),
                        configManager.getMysqlPoolSize(),
                        getDataFolder()
                );
                getLogger().info("Подключение к MySQL: " + configManager.getMysqlHost());
            } else {
                databaseManager = new DatabaseManager(
                        this,
                        "sqlite",
                        null, 0, null, null, null, 1,
                        getDataFolder()
                );
                getLogger().info("Используется SQLite (локальное хранение)");
            }
            return true;
        } catch (Exception e) {
            getLogger().severe("Ошибка подключения к базе данных: " + e.getMessage());
            return false;
        }
    }

    // ─── Геттеры для доступа из других классов ────────────────

    public ConfigManager getConfigManager() { return configManager; }
    public DatabaseManager getDatabaseManager() { return databaseManager; }
    public ClanManager getClanManager() { return clanManager; }
    public VaultHook getVaultHook() { return vaultHook; }
    public AltarManager getAltarManager() { return altarManager; }
}
