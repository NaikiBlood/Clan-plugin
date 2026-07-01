package clan.altar.model;

import org.bukkit.Color;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class AltarBlueprintTest {

    private static RelativeBlock dummyBlock(int dx, int dy, int dz) {
        return new RelativeBlock(dx, dy, dz, Material.DIAMOND_BLOCK, Color.BLUE, "BLUE", "Diamond Block");
    }

    // ---- Basic construction ----

    @Test
    void constructorSetsFieldsCorrectly() {
        List<RelativeBlock> blocks = List.of(dummyBlock(1, 0, 0), dummyBlock(-1, 0, 0));
        AltarBlueprint bp = new AltarBlueprint("basic", "Basic Altar", 1,
                Material.BEACON, blocks);

        assertEquals("basic", bp.id());
        assertEquals("Basic Altar", bp.displayName());
        assertEquals(1, bp.level());
        assertEquals(Material.BEACON, bp.coreMaterial());
        assertEquals(2, bp.blocks().size());
        assertTrue(bp.abilities().isEmpty());
    }

    @Test
    void blocksListIsImmutable() {
        List<RelativeBlock> blocks = List.of(dummyBlock(1, 0, 0));
        AltarBlueprint bp = new AltarBlueprint("test", "Test", 1, Material.BEACON, blocks);

        assertThrows(UnsupportedOperationException.class, () -> bp.blocks().add(dummyBlock(2, 0, 0)));
    }

    @Test
    void totalCountReturnsBlockCount() {
        List<RelativeBlock> blocks = List.of(dummyBlock(1, 0, 0), dummyBlock(0, 1, 0), dummyBlock(0, 0, 1));
        AltarBlueprint bp = new AltarBlueprint("test", "Test", 1, Material.BEACON, blocks);

        assertEquals(3, bp.totalCount());
    }

    // ---- Abilities ----

    @Test
    void abilitiesConstructorNormalizesCase() {
        AltarBlueprint bp = new AltarBlueprint("test", "Test", 1, Material.BEACON,
                List.of(dummyBlock(1, 0, 0)),
                Set.of("Teleport", "HEAL", "  buff  "));

        assertTrue(bp.hasAbility("teleport"));
        assertTrue(bp.hasAbility("heal"));
        assertTrue(bp.hasAbility("buff"));
    }

    @Test
    void hasAbilityIsCaseInsensitive() {
        AltarBlueprint bp = new AltarBlueprint("test", "Test", 1, Material.BEACON,
                List.of(dummyBlock(1, 0, 0)),
                Set.of("teleport"));

        assertTrue(bp.hasAbility("TELEPORT"));
        assertTrue(bp.hasAbility("Teleport"));
        assertTrue(bp.hasAbility("teleport"));
    }

    @Test
    void hasAbilityReturnsFalseForMissingAbility() {
        AltarBlueprint bp = new AltarBlueprint("test", "Test", 1, Material.BEACON,
                List.of(dummyBlock(1, 0, 0)),
                Set.of("teleport"));

        assertFalse(bp.hasAbility("fly"));
    }

    @Test
    void hasAbilityReturnsFalseForNull() {
        AltarBlueprint bp = new AltarBlueprint("test", "Test", 1, Material.BEACON,
                List.of(dummyBlock(1, 0, 0)),
                Set.of("teleport"));

        assertFalse(bp.hasAbility(null));
    }

    @Test
    void abilitiesIgnoresNullAndBlankEntries() {
        AltarBlueprint bp = new AltarBlueprint("test", "Test", 1, Material.BEACON,
                List.of(dummyBlock(1, 0, 0)),
                Set.of("teleport", "", "  "));

        assertEquals(1, bp.abilities().size());
        assertTrue(bp.hasAbility("teleport"));
    }

    @Test
    void abilitiesSetIsUnmodifiable() {
        AltarBlueprint bp = new AltarBlueprint("test", "Test", 1, Material.BEACON,
                List.of(dummyBlock(1, 0, 0)),
                Set.of("teleport"));

        assertThrows(UnsupportedOperationException.class, () -> bp.abilities().add("fly"));
    }

    @Test
    void defaultConstructorHasEmptyAbilities() {
        AltarBlueprint bp = new AltarBlueprint("test", "Test", 1, Material.BEACON,
                List.of(dummyBlock(1, 0, 0)));

        assertTrue(bp.abilities().isEmpty());
        assertFalse(bp.hasAbility("anything"));
    }

    @Test
    void hasAbilityTrimsWhitespace() {
        AltarBlueprint bp = new AltarBlueprint("test", "Test", 1, Material.BEACON,
                List.of(dummyBlock(1, 0, 0)),
                Set.of("teleport"));

        assertTrue(bp.hasAbility("  teleport  "));
    }

    // ---- Level ----

    @Test
    void levelReturnsCorrectValue() {
        AltarBlueprint bp1 = new AltarBlueprint("basic", "Basic", 1, Material.BEACON,
                List.of(dummyBlock(1, 0, 0)));
        AltarBlueprint bp2 = new AltarBlueprint("advanced", "Advanced", 3, Material.BEACON,
                List.of(dummyBlock(1, 0, 0)));

        assertEquals(1, bp1.level());
        assertEquals(3, bp2.level());
    }
}
