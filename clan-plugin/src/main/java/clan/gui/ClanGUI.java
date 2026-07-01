package clan.gui;

import clan.manager.ClanManager;
import clan.manager.ConfigManager;
import clan.model.Clan;
import org.bukkit.entity.Player;

/**
 * GUI кланового меню.
 */
public class ClanGUI {

    private final ClanManager clanManager;
    private final ConfigManager configManager;
    private final Player player;
    private final Clan clan;

    public ClanGUI(ClanManager clanManager, ConfigManager configManager, Player player, Clan clan) {
        this.clanManager = clanManager;
        this.configManager = configManager;
        this.player = player;
        this.clan = clan;
    }

    public void openMainMenu() {
        // TODO: implement
    }
}
