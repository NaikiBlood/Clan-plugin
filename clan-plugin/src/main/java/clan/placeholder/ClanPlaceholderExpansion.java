package clan.placeholder;

import clan.manager.ClanManager;
import clan.model.Clan;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.text.DecimalFormat;

/**
 * Интеграция с PlaceholderAPI.
 * Предоставляет плейсхолдеры: %clan_name%, %clan_tag%, %clan_level%,
 * %clan_xp%, %clan_balance%, %clan_members%, %clan_max_members%, %clan_online%
 */
public class ClanPlaceholderExpansion extends PlaceholderExpansion {

    private final ClanManager clanManager;

    public ClanPlaceholderExpansion(ClanManager clanManager) {
        this.clanManager = clanManager;
    }

    @Override
    public @NotNull String getIdentifier() {
        return "clan";
    }

    @Override
    public @NotNull String getAuthor() {
        return "ClanPlugin";
    }

    @Override
    public @NotNull String getVersion() {
        return "1.0.0";
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public @Nullable String onPlaceholderRequest(Player player, @NotNull String params) {
        if (player == null) return "";

        Clan clan = clanManager.getPlayerClan(player.getUniqueId());
        if (clan == null) {
            return switch (params.toLowerCase()) {
                case "has_clan" -> "false";
                default -> "";
            };
        }

        return switch (params.toLowerCase()) {
            case "name" -> clan.getName();
            case "tag" -> clan.getTag();
            case "level" -> String.valueOf(clan.getLevel());
            case "xp" -> String.valueOf(clan.getXp());
            case "balance" -> new DecimalFormat("#,##0.00").format(clan.getBalance());
            case "members" -> String.valueOf(clan.getMembers().size());
            case "max_members" -> String.valueOf(10); // Будет заменяться из конфига
            case "online" -> String.valueOf(clanManager.getOnlineCount(clan));
            case "has_clan" -> "true";
            case "leader" -> {
                org.bukkit.OfflinePlayer leader = org.bukkit.Bukkit.getOfflinePlayer(clan.getLeaderId());
                yield leader.getName() != null ? leader.getName() : "Неизвестно";
            }
            default -> null;
        };
    }
}
