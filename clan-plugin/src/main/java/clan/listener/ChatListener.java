package clan.listener;

import clan.manager.ClanManager;
import clan.model.Clan;
import clan.util.MessageUtil;
import io.papermc.paper.chat.ChatRenderer;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

/**
 * Слушатель чата: @ для кланового чата + тег клана после ника.
 */
public class ChatListener implements Listener {

    private final ClanManager clanManager;

    public ChatListener(ClanManager clanManager) {
        this.clanManager = clanManager;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onAsyncChat(AsyncChatEvent event) {
        Player player = event.getPlayer();
        String plain = PlainTextComponentSerializer.plainText().serialize(event.message());

        // @префикс — клановый чат
        if (plain.startsWith("@")) {
            event.setCancelled(true);
            Clan clan = clanManager.getPlayerClan(player.getUniqueId());
            if (clan == null) {
                MessageUtil.send(player, "<red>Вы не в клане");
                return;
            }
            String msg = plain.substring(1).trim();
            if (!msg.isEmpty()) clanManager.sendClanChatMessage(clan, player, msg);
            return;
        }

        // Тег клана после ника в общем чате
        Clan clan = clanManager.getPlayerClan(player.getUniqueId());
        if (clan == null) return;

        Component tag = MessageUtil.deserialize("<dark_gray>[<gold>" + clan.getTag() + "<dark_gray>] ");

        event.renderer(ChatRenderer.viewerUnaware((source, sourceDisplayName, message) -> {
            return tag.append(sourceDisplayName).append(MessageUtil.deserialize(" <dark_gray>»</dark_gray> ")).append(message);
        }));
    }
}
