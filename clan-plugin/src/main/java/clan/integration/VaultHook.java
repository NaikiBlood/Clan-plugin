package clan.integration;

import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.RegisteredServiceProvider;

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
     */
    public void withdraw(Player player, double amount) {
        if (economy == null) return;
        economy.withdrawPlayer(player, amount);
    }

    /**
     * Начислить средства игроку.
     */
    public void deposit(Player player, double amount) {
        if (economy == null) return;
        economy.depositPlayer(player, amount);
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
