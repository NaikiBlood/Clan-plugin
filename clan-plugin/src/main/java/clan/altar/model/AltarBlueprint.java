package clan.altar.model;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Чертёж (шаблон) алтаря: материал ядра + список относительных блоков.
 * Иммутабелен — один и тот же чертёж используется для всех экземпляров алтарей.
 *
 * Чертежи нумеруются уровнями ({@link #level()}), что позволяет реализовать
 * «улучшение» алтаря: следующий уровень — это просто более крупный чертёж.
 */
public final class AltarBlueprint {

    private final String id;
    private final String displayName;
    private final int level;
    private final Material coreMaterial;
    private final List<RelativeBlock> blocks;
    /** Способности активированного алтаря (например, "teleport"). В нижнем регистре. */
    private final Set<String> abilities;

    public AltarBlueprint(String id, String displayName, int level,
                          Material coreMaterial, List<RelativeBlock> blocks) {
        this(id, displayName, level, coreMaterial, blocks, Collections.emptySet());
    }

    public AltarBlueprint(String id, String displayName, int level,
                          Material coreMaterial, List<RelativeBlock> blocks, Set<String> abilities) {
        this.id = id;
        this.displayName = displayName;
        this.level = level;
        this.coreMaterial = coreMaterial;
        this.blocks = List.copyOf(blocks);
        Set<String> ab = new LinkedHashSet<>();
        for (String a : abilities) {
            if (a != null && !a.isBlank()) ab.add(a.trim().toLowerCase(Locale.ROOT));
        }
        this.abilities = Collections.unmodifiableSet(ab);
    }

    public String id() { return id; }
    public String displayName() { return displayName; }
    public int level() { return level; }
    public Material coreMaterial() { return coreMaterial; }
    public List<RelativeBlock> blocks() { return blocks; }
    public Set<String> abilities() { return abilities; }

    /** Есть ли у чертежа указанная способность (регистр игнорируется). */
    public boolean hasAbility(String ability) {
        return ability != null && abilities.contains(ability.trim().toLowerCase(Locale.ROOT));
    }

    /**
     * Считает блоки, которых не хватает для завершения алтаря у заданного ядра.
     * <p>
     * ВАЖНО: метод читает блоки мира — должен вызываться в основном потоке сервера.
     *
     * @param core локация центрального блока (Ядра)
     * @return неизменяемый список недостающих относительных блоков
     */
    public List<RelativeBlock> findMissing(Location core) {
        World world = core.getWorld();
        if (world == null) return Collections.emptyList();

        List<RelativeBlock> missing = new ArrayList<>();
        for (RelativeBlock rb : blocks) {
            Block actual = rb.toWorld(core).getBlock();
            if (actual.getType() != rb.material()) {
                missing.add(rb);
            }
        }
        return Collections.unmodifiableList(missing);
    }

    /**
     * Полностью ли собран алтарь (все блоки на местах).
     */
    public boolean isComplete(Location core) {
        return findMissing(core).isEmpty();
    }

    /**
     * Сколько блоков уже установлено правильно (для прогресс-бара / scoreboard).
     */
    public int placedCount(Location core) {
        return blocks.size() - findMissing(core).size();
    }

    public int totalCount() {
        return blocks.size();
    }

    /**
     * Проверяет, является ли локация loc частью чертежа относительно ядра core.
     */
    public boolean isPart(Location core, Location loc) {
        if (!core.getWorld().equals(loc.getWorld())) return false;
        
        // Проверка ядра
        if (core.getBlockX() == loc.getBlockX() && 
            core.getBlockY() == loc.getBlockY() && 
            core.getBlockZ() == loc.getBlockZ()) return true;

        // Проверка всех блоков структуры
        for (RelativeBlock rb : blocks) {
            Location bLoc = rb.toWorld(core);
            if (bLoc.getBlockX() == loc.getBlockX() &&
                bLoc.getBlockY() == loc.getBlockY() &&
                bLoc.getBlockZ() == loc.getBlockZ()) return true;
        }
        return false;
    }
}
