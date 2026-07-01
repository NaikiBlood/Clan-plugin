package clan.gui;

import clan.altar.AltarManager;
import clan.integration.VaultHook;
import clan.manager.ClanManager;
import clan.manager.ConfigManager;
import org.bukkit.event.Listener;

/**
 * Слушатель кликов в GUI.
 */
public class GUIClickListener implements Listener {

    private final ClanManager clanManager;
    private final ConfigManager configManager;
    private final VaultHook vaultHook;
    private final AltarManager altarManager;

    public GUIClickListener(ClanManager clanManager, ConfigManager configManager, VaultHook vaultHook, AltarManager altarManager) {
        this.clanManager = clanManager;
        this.configManager = configManager;
        this.vaultHook = vaultHook;
        this.altarManager = altarManager;
    }
}
