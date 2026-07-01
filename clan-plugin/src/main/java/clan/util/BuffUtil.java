package clan.util;

import clan.manager.ConfigManager;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * Утилита для парсинга и применения/снятия баффов (эффектов зелий) клана.
 * Формат баффа: "EFFECT_NAME:AMPLIFIER" (например, "SPEED:1").
 */
public final class BuffUtil {

    private BuffUtil() {}

    /**
     * Применяет список баффов ко всем онлайн-игрокам из списка UUID.
     */
    public static void applyBuffs(List<String> buffs, Collection<UUID> memberUuids) {
        if (buffs == null) return;
        for (String buff : buffs) {
            ParsedBuff parsed = parse(buff);
            if (parsed == null) continue;
            for (UUID uuid : memberUuids) {
                Player player = Bukkit.getPlayer(uuid);
                if (player != null && player.isOnline()) {
                    player.addPotionEffect(new PotionEffect(
                            parsed.effectType, PotionEffect.INFINITE_DURATION,
                            parsed.amplifier, false, false));
                }
            }
        }
    }

    /**
     * Снимает все баффы, определённые во всех уровнях, с указанного игрока.
     */
    public static void removeAllBuffs(Player player, Collection<ConfigManager.LevelConfig> levelConfigs) {
        for (ConfigManager.LevelConfig lc : levelConfigs) {
            if (lc.buffs() == null) continue;
            for (String buff : lc.buffs()) {
                ParsedBuff parsed = parse(buff);
                if (parsed != null) {
                    player.removePotionEffect(parsed.effectType);
                }
            }
        }
    }

    /**
     * Парсит строку баффа формата "EFFECT_NAME:AMPLIFIER".
     * Возвращает null, если формат невалиден или тип эффекта неизвестен.
     */
    public static ParsedBuff parse(String buff) {
        if (buff == null) return null;
        String[] parts = buff.split(":");
        if (parts.length != 2) return null;
        PotionEffectType effectType = PotionEffectType.getByName(parts[0]);
        if (effectType == null) return null;
        try {
            int amplifier = Integer.parseInt(parts[1]);
            return new ParsedBuff(effectType, amplifier);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * Распарсенный бафф: тип эффекта + уровень усиления.
     */
    public record ParsedBuff(PotionEffectType effectType, int amplifier) {}
}
