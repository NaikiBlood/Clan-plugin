package clan.listener;

import clan.manager.ClanManager;
import clan.manager.ConfigManager;
import clan.model.Clan;
import org.bukkit.Material;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDeathEvent;

/**
 * Слушатель для начисления опыта клана за различные действия.
 */
public class XPGainListener implements Listener {

    private final ClanManager clanManager;
    private final ConfigManager configManager;

    public XPGainListener(ClanManager clanManager, ConfigManager configManager) {
        this.clanManager = clanManager;
        this.configManager = configManager;
    }

    @EventHandler
    public void onEntityDeath(EntityDeathEvent event) {
        // Убийство мобов
        if (event.getEntity() instanceof Player target) {
            // Убийство игрока
            Player killer = target.getKiller();
            if (killer == null) return;

            Clan clan = clanManager.getPlayerClan(killer.getUniqueId());
            if (clan == null) return;

            int xp = configManager.getXpSources().getOrDefault("player-kill", 0);
            if (xp > 0) {
                clanManager.addXp(clan, xp);
            }
        } else {
            // Убийство моба
            Player killer = event.getEntity().getKiller();
            if (killer == null) return;

            Clan clan = clanManager.getPlayerClan(killer.getUniqueId());
            if (clan == null) return;

            int xp = configManager.getXpSources().getOrDefault("mob-kill", 0);
            if (xp > 0) {
                clanManager.addXp(clan, xp);
            }
        }
    }

    @EventHandler
    public void onBlockBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();
        Clan clan = clanManager.getPlayerClan(player.getUniqueId());
        if (clan == null) return;

        Material type = event.getBlock().getType();
        int xp = getXpForOre(type);

        if (xp > 0) {
            clanManager.addXp(clan, xp);
        }
    }

    /**
     * Определяет количество XP за добычу конкретной руды.
     */
    private int getXpForOre(Material material) {
        return switch (material) {
            case DIAMOND_ORE, DEEPSLATE_DIAMOND_ORE ->
                    configManager.getXpSources().getOrDefault("mine-diamond", 0);
            case EMERALD_ORE, DEEPSLATE_EMERALD_ORE ->
                    configManager.getXpSources().getOrDefault("mine-emerald", 0);
            case IRON_ORE, DEEPSLATE_IRON_ORE ->
                    configManager.getXpSources().getOrDefault("mine-iron", 0);
            case GOLD_ORE, DEEPSLATE_GOLD_ORE ->
                    configManager.getXpSources().getOrDefault("mine-gold", 0);
            case COPPER_ORE, DEEPSLATE_COPPER_ORE ->
                    configManager.getXpSources().getOrDefault("mine-copper", 0);
            case ANCIENT_DEBRIS ->
                    configManager.getXpSources().getOrDefault("mine-netherite-scrap", 0);
            default -> 0;
        };
    }
}
