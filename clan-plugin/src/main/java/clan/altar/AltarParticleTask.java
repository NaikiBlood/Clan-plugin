package clan.altar;

import clan.altar.model.AltarInstance;
import clan.altar.model.RelativeBlock;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.Collection;
import java.util.List;

/**
 * Таска рендера «проекции» алтаря.
 * <p>
 * Циклично подсвечивает места недостающих блоков частицами DUST с цветом из чертежа.
 * Для алтарей типа "distorter" (и Future) дополнительно рисует спираль вокруг ядра
 * при активации.
 */
public final class AltarParticleTask extends BukkitRunnable {

    private static final int PARTICLE_COUNT = 4;
    private static final double SPREAD = 0.18;
    private static final float DUST_SIZE = 1.2f;

    // Параметры спирали для активированных алтарей с id "distorter"
    private static final double SPIRAL_RADIUS = 1.5;
    private static final double SPIRAL_HEIGHT = 2.0;
    private static final int SPIRAL_STEPS = 16;
    private static final float SPIRAL_DUST_SIZE = 0.8f;

    private final AltarManager manager;
    private final double radius;
    private final double radiusSq;

    /** Угловой сдвиг для анимации спирали (увеличивается каждый тик). */
    private double spiralAngle = 0.0;

    public AltarParticleTask(AltarManager manager, double radius) {
        this.manager = manager;
        this.radius = radius;
        this.radiusSq = radius * radius;
    }

    @Override
    public void run() {
        spiralAngle += 0.2;
        if (spiralAngle > Math.PI * 2) spiralAngle -= Math.PI * 2;

        Collection<AltarInstance> active = manager.getProjectingAltars();

        // ─── 1. Проекция недостающих блоков ──────────────────────────────────
        for (AltarInstance altar : active) {
            Location core = altar.core();
            World world = core.getWorld();
            if (world == null || !world.isChunkLoaded(core.getBlockX() >> 4, core.getBlockZ() >> 4)) continue;

            List<Player> viewers = world.getPlayers().stream()
                    .filter(p -> p.getLocation().distanceSquared(core) <= radiusSq)
                    .toList();
            if (viewers.isEmpty()) continue;

            List<RelativeBlock> missing = altar.findMissing();
            if (missing.isEmpty()) {
                manager.stopProjection(altar);
                continue;
            }

            for (RelativeBlock rb : missing) {
                Location point = rb.particlePoint(core);
                Particle.DustOptions dust = new Particle.DustOptions(rb.color(), DUST_SIZE);
                for (Player viewer : viewers) {
                    viewer.spawnParticle(Particle.DUST, point,
                            PARTICLE_COUNT, SPREAD, SPREAD, SPREAD, 0.0, dust);
                }
            }
        }

        // ─── 2. Спиральные частицы для активированных алтарей типа «distorter» ───
        for (AltarInstance altar : manager.getClanAltars()) {
            if (!altar.isActivated()) continue;
            if (!altar.blueprint().id().equals("distorter")) continue;

            Location core = altar.core();
            World world = core.getWorld();
            if (world == null || !world.isChunkLoaded(core.getBlockX() >> 4, core.getBlockZ() >> 4)) continue;

            List<Player> viewers = world.getPlayers().stream()
                    .filter(p -> p.getLocation().distanceSquared(core) <= radiusSq)
                    .toList();
            if (viewers.isEmpty()) continue;

            spawnSpiral(world, core, viewers);
        }
    }

    /**
     * Рисует двойную спираль — фиолетовую (#800080) и голубую (#00FFFF) — вокруг ядра.
     */
    private void spawnSpiral(World world, Location core, List<Player> viewers) {
        Color purple = Color.fromRGB(0x80, 0x00, 0x80);
        Color cyan   = Color.fromRGB(0x00, 0xFF, 0xFF);

        for (int i = 0; i < SPIRAL_STEPS; i++) {
            double progress = (double) i / SPIRAL_STEPS; // 0..1
            double angle1 = spiralAngle + progress * Math.PI * 2;
            double angle2 = spiralAngle + progress * Math.PI * 2 + Math.PI; // вторая нить — смещена на π

            double x1 = core.getX() + 0.5 + Math.cos(angle1) * SPIRAL_RADIUS;
            double z1 = core.getZ() + 0.5 + Math.sin(angle1) * SPIRAL_RADIUS;
            double y1 = core.getY() + progress * SPIRAL_HEIGHT;

            double x2 = core.getX() + 0.5 + Math.cos(angle2) * SPIRAL_RADIUS;
            double z2 = core.getZ() + 0.5 + Math.sin(angle2) * SPIRAL_RADIUS;
            double y2 = core.getY() + progress * SPIRAL_HEIGHT;

            Particle.DustOptions dustPurple = new Particle.DustOptions(purple, SPIRAL_DUST_SIZE);
            Particle.DustOptions dustCyan   = new Particle.DustOptions(cyan,   SPIRAL_DUST_SIZE);

            for (Player viewer : viewers) {
                viewer.spawnParticle(Particle.DUST,
                        x1, y1, z1, 1, 0, 0, 0, 0.0, dustPurple);
                viewer.spawnParticle(Particle.DUST,
                        x2, y2, z2, 1, 0, 0, 0, 0.0, dustCyan);
            }
        }
    }
}
