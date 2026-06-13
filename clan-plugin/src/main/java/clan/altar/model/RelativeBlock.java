package clan.altar.model;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;

/**
 * Один блок схемы алтаря, заданный относительно центрального блока (Ядра).
 *
 * @param dx          смещение по X относительно ядра
 * @param dy          смещение по Y относительно ядра
 * @param dz          смещение по Z относительно ядра
 * @param material    требуемый материал блока
 * @param color       цвет частицы-проекции (RGB)
 * @param colorName   человекочитаемое название цвета для чата (например, "ГОЛУБЫМИ")
 * @param displayName человекочитаемое название блока для чата (например, "Алмазный блок")
 */
public record RelativeBlock(int dx, int dy, int dz,
                            Material material,
                            Color color,
                            String colorName,
                            String displayName) {

    /**
     * Возвращает абсолютную позицию блока в мире для заданного ядра.
     */
    public Location toWorld(Location core) {
        return core.clone().add(dx, dy, dz);
    }

    /**
     * Точка, в которой рендерится частица-проекция — центр клетки блока.
     */
    public Location particlePoint(Location core) {
        return core.clone().add(dx + 0.5, dy + 0.5, dz + 0.5);
    }
}
