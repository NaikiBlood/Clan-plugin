package clan.altar;

import clan.manager.ClanManager;
import clan.manager.ConfigManager;
import org.bukkit.event.Listener;

/**
 * Слушатель постройки алтаря.
 */
public class AltarBuildListener implements Listener {

    private final AltarManager altarManager;
    private final ClanManager clanManager;
    private final ConfigManager configManager;

    public AltarBuildListener(AltarManager altarManager, ClanManager clanManager, ConfigManager configManager) {
        this.altarManager = altarManager;
        this.clanManager = clanManager;
        this.configManager = configManager;
    }
}
