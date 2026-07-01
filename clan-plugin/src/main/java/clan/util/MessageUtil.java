package clan.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.entity.Player;

/**
 * Утилита для отправки MiniMessage-сообщений игрокам.
 * Все сообщения автоматически получают префикс {@code <italic:false>}.
 */
public final class MessageUtil {

    private static final MiniMessage MM = MiniMessage.miniMessage();

    private MessageUtil() {}

    /**
     * Десериализует MiniMessage строку с автоматическим отключением курсива.
     */
    public static Component deserialize(String miniMessage) {
        return MM.deserialize("<italic:false>" + miniMessage);
    }

    /**
     * Отправляет MiniMessage сообщение игроку.
     */
    public static void send(Player player, String miniMessage) {
        player.sendMessage(deserialize(miniMessage));
    }

    /**
     * Возвращает общий экземпляр MiniMessage (для случаев, когда нужен raw доступ).
     */
    public static MiniMessage miniMessage() {
        return MM;
    }
}
