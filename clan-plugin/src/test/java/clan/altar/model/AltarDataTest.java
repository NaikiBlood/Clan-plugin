package clan.altar.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AltarDataTest {

    @Test
    void recordFieldsAreAccessible() {
        AltarData data = new AltarData(1, 10, "world", 100, 64, 200, "basic", false);

        assertEquals(1, data.id());
        assertEquals(10, data.clanId());
        assertEquals("world", data.world());
        assertEquals(100, data.x());
        assertEquals(64, data.y());
        assertEquals(200, data.z());
        assertEquals("basic", data.blueprintId());
        assertFalse(data.activated());
    }

    @Test
    void activatedFieldWhenTrue() {
        AltarData data = new AltarData(2, 5, "nether", 0, 0, 0, "advanced", true);
        assertTrue(data.activated());
    }

    @Test
    void equalityBetweenSameValues() {
        AltarData a = new AltarData(1, 10, "world", 100, 64, 200, "basic", false);
        AltarData b = new AltarData(1, 10, "world", 100, 64, 200, "basic", false);
        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
    }

    @Test
    void inequalityWhenFieldsDiffer() {
        AltarData a = new AltarData(1, 10, "world", 100, 64, 200, "basic", false);
        AltarData b = new AltarData(2, 10, "world", 100, 64, 200, "basic", false);
        assertNotEquals(a, b);
    }

    @Test
    void inequalityForDifferentBlueprintId() {
        AltarData a = new AltarData(1, 10, "world", 100, 64, 200, "basic", false);
        AltarData b = new AltarData(1, 10, "world", 100, 64, 200, "advanced", false);
        assertNotEquals(a, b);
    }

    @Test
    void inequalityForDifferentActivatedState() {
        AltarData a = new AltarData(1, 10, "world", 100, 64, 200, "basic", false);
        AltarData b = new AltarData(1, 10, "world", 100, 64, 200, "basic", true);
        assertNotEquals(a, b);
    }

    @Test
    void toStringContainsFieldValues() {
        AltarData data = new AltarData(1, 10, "world", 100, 64, 200, "basic", false);
        String str = data.toString();
        assertTrue(str.contains("world"));
        assertTrue(str.contains("basic"));
    }

    @Test
    void negativeCoordinatesAreValid() {
        AltarData data = new AltarData(1, 1, "world", -500, -64, -300, "basic", false);
        assertEquals(-500, data.x());
        assertEquals(-64, data.y());
        assertEquals(-300, data.z());
    }
}
