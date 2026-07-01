package clan.integration;

import net.milkbowl.vault.economy.Economy;
import net.milkbowl.vault.economy.EconomyResponse;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.RegisteredServiceProvider;

import java.util.logging.Level;

/**
 * Интеграция с Vault для экономики.
 * Отвечает за проверку баланса, списание и начисление средств.
 */
public class VaultHook {

    private Economy economy;

    /**
     * Попытка подключиться к Vault.
     * @return true, если Vault успешно подключён.
     */
    public boolean setup() {
        if (Bukkit.getPluginManager().getPlugin("Vault") == null) {
            return false;
        }

        RegisteredServiceProvider<Economy> rsp = Bukkit.getServicesManager().getRegistration(Economy.class);
        if (rsp == null) {
            return false;
        }

        economy = rsp.getProvider();
        return economy != null;
    }

    /**
     * Проверить, достаточно ли средств у игрока.
     */
    public boolean hasBalance(Player player, double amount) {
        if (economy == null) return false;
        return economy.has(player, amount);
    }

    /**
     * Списать средства у игрока.
     * @return true если списание успешно, false при ошибке или отсутствии Vault
     */
    public boolean withdraw(Player player, double amount) {
        if (economy == null) return false;
        EconomyResponse response = economy.withdrawPlayer(player, amount);
        if (!response.transactionSuccess()) {
            Bukkit.getLogger().log(Level.WARNING,
                    "[ClanPlugin] Vault withdraw failed for " + player.getName()
                            + ": " + response.errorMessage);
            return false;
        }
        return true;
    }

    /**
     * Начислить средства игроку.
     * @return true если начисление успешно, false при ошибке или отсутствии Vault
     */
    public boolean deposit(Player player, double amount) {
        if (economy == null) return false;
        EconomyResponse response = economy.depositPlayer(player, amount);
        if (!response.transactionSuccess()) {
            Bukkit.getLogger().log(Level.WARNING,
                    "[ClanPlugin] Vault deposit failed for " + player.getName()
                            + ": " + response.errorMessage);
            return false;
        }
        return true;
    }

    /**
     * Получить баланс игрока.
     */
    public double getBalance(Player player) {
        if (economy == null) return 0;
        return economy.getBalance(player);
    }

    public Economy getEconomy() {
        return economy;
    }
}
