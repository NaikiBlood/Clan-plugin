package clan.altar.model;

import org.bukkit.Location;

import java.util.List;

/**
 * Конкретный алтарь в мире: чертёж + локация ядра + клан-владелец.
 * Хранит состояние «проекции» (включена ли подсветка партиклами).
 */
public final class AltarInstance {

    /** id строки в БД; -1 пока алтарь не сохранён. */
    private int id;
    private final int clanId;
    private final Location core;
    private AltarBlueprint blueprint;
    private boolean projecting;
    private boolean activated;

    /** Основной конструктор — id алтаря известен (загрузка из БД). */
    public AltarInstance(int id, int clanId, Location core, AltarBlueprint blueprint) {
        this.id = id;
        this.clanId = clanId;
        // фиксируем целочисленные координаты блока ядра
        this.core = core.getBlock().getLocation();
        this.blueprint = blueprint;
    }

    /** Конструктор без id — для нового алтаря до INSERT в БД. */
    public AltarInstance(int clanId, Location core, AltarBlueprint blueprint) {
        this(-1, clanId, core, blueprint);
    }

    public int id() { return id; }
    public void setId(int id) { this.id = id; }

    public int clanId() { return clanId; }
    public Location core() { return core.clone(); }
    public AltarBlueprint blueprint() { return blueprint; }

    /** Переключает чертёж (например, при улучшении алтаря на следующий уровень). */
    public void setBlueprint(AltarBlueprint blueprint) { this.blueprint = blueprint; }

    public boolean isProjecting() { return projecting; }
    public void setProjecting(boolean projecting) { this.projecting = projecting; }

    public boolean isActivated() { return activated; }
    public void setActivated(boolean activated) { this.activated = activated; }

    // ─── Делегаты к чертежу (для удобства таски и менеджера) ──────────────────

    public List<RelativeBlock> findMissing() {
        return blueprint.findMissing(core);
    }

    public boolean isComplete() {
        return blueprint.isComplete(core);
    }

    public int placedCount() {
        return blueprint.placedCount(core);
    }

    public int totalCount() {
        return blueprint.totalCount();
    }

    /** Уникальный ключ алтаря — по координатам ядра. Удобно для Map активных алтарей. */
    public String key() {
        return core.getWorld().getName() + ":" + core.getBlockX() + ":" + core.getBlockY() + ":" + core.getBlockZ();
    }
}
