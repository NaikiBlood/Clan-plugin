package clan.util;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Утилита для работы с коллекциями игроков.
 */
public final class PlayerUtil {

    private PlayerUtil() {}

    /**
     * Возвращает список онлайн-игроков из коллекции UUID.
     */
    public static List<Player> getOnlinePlayers(Collection<UUID> uuids) {
        return uuids.stream()
                .map(Bukkit::getPlayer)
                .filter(Objects::nonNull)
                .filter(Player::isOnline)
                .collect(Collectors.toList());
    }

    /**
     * Подсчитывает количество онлайн-игроков из коллекции UUID.
     */
    public static int countOnline(Collection<UUID> uuids) {
        return (int) uuids.stream()
                .map(Bukkit::getPlayer)
                .filter(Objects::nonNull)
                .filter(Player::isOnline)
                .count();
    }
}
