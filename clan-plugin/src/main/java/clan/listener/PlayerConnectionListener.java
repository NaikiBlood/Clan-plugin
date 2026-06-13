package clan.listener;

import clan.manager.ClanManager;
import clan.model.Clan;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

/**
 * Слушатель подключения/отключения игроков.
 * Применяет баффы при входе в игру.
 */
public class PlayerConnectionListener implements Listener {

    private final ClanManager clanManager;

    public PlayerConnectionListener(ClanManager clanManager) {
        this.clanManager = clanManager;
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        Clan clan = clanManager.getPlayerClan(player.getUniqueId());
        if (clan != null) {
            clanManager.applyBuffEffects(clan);
        }
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        // При выходе баффы снимаются автоматически (эффекты исчезают при выходе)
    }
}
