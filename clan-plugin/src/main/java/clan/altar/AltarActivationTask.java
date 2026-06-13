package clan.altar;

import clan.altar.model.AltarInstance;
import clan.manager.ClanManager;
import clan.model.Clan;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Активация алтаря: участник клана должен встать на ядро сверху и простоять
 * {@link AltarManager#ACTIVATION_SECONDS} секунд (при условии, что все блоки собраны).
 * <p>
 * Запускается раз в секунду. Работает в основном потоке (чтение блоков/мира).
 */
public final class AltarActivationTask extends BukkitRunnable {

    private static final MiniMessage mm = MiniMessage.miniMessage();

    private final AltarManager manager;
    private final ClanManager clanManager;

    /** Сколько секунд игрок непрерывно стоит на ядре. */
    private final Map<UUID, Integer> standing = new ConcurrentHashMap<>();

    public AltarActivationTask(AltarManager manager, ClanManager clanManager) {
        this.manager = manager;
        this.clanManager = clanManager;
    }

    @Override
    public void run() {
        Set<UUID> standingNow = new HashSet<>();

        for (AltarInstance altar : manager.getClanAltars()) {
            if (altar.isActivated()) continue;

            Location core = altar.core();
            World world = core.getWorld();
            if (world == null || !world.isChunkLoaded(core.getBlockX() >> 4, core.getBlockZ() >> 4)) continue;

            // Ищем игроков поблизости (в радиусе 2 блоков от ядра)
            for (Player p : world.getPlayers()) {
                Location pl = p.getLocation();
                if (!pl.getWorld().equals(world) || pl.distanceSquared(core) > 4.0) continue;

                // Активировать может только участник клана-владельца.
                Clan clan = clanManager.getPlayerClan(p.getUniqueId());
                if (clan == null || clan.getId() != altar.clanId()) continue;

                standingNow.add(p.getUniqueId());

                if (!altar.isComplete()) {
                    standing.remove(p.getUniqueId());
                    p.sendActionBar(mm.deserialize(
                            "<italic:false><red>Алтарь не достроен — соберите все блоки"));
                    continue;
                }

                int secs = standing.merge(p.getUniqueId(), 1, Integer::sum);
                int left = AltarManager.ACTIVATION_SECONDS - secs;

                if (left > 0) {
                    world.playSound(core, Sound.BLOCK_NOTE_BLOCK_PLING, 0.7f, 1.0f + secs * 0.2f);
                    p.sendActionBar(mm.deserialize(
                            "<italic:false><aqua>Активация алтаря... <yellow>" + left + " сек"));
                } else {
                    activate(altar, p, world, core);
                    standing.remove(p.getUniqueId());
                }
            }
        }

        // Сбрасываем счётчики тем, кто сошёл с ядра.
        standing.keySet().retainAll(standingNow);
    }

    private void activate(AltarInstance altar, Player activator, World world, Location core) {
        manager.activate(altar);

        Location center = core.clone().add(0.5, 1.0, 0.5);
        world.spawnParticle(Particle.TOTEM_OF_UNDYING, center, 80, 0.6, 0.8, 0.6, 0.4);
        world.spawnParticle(Particle.END_ROD, center, 40, 0.4, 0.6, 0.4, 0.05);
        world.playSound(core, Sound.BLOCK_BEACON_ACTIVATE, 1.0f, 1.0f);
        world.playSound(core, Sound.UI_TOAST_CHALLENGE_COMPLETE, 1.0f, 1.0f);

        Clan clan = clanManager.getClanById(altar.clanId());
        Component msg = mm.deserialize(
                "<italic:false><gradient:#FFD700:#FF55FF>✦ Алтарь клана активирован игроком "
                        + activator.getName() + "! ✦</gradient>");
        if (clan != null) {
            for (Player member : clanManager.getOnlineMembers(clan)) {
                member.sendMessage(msg);
            }
        } else {
            activator.sendMessage(msg);
        }
    }
}
