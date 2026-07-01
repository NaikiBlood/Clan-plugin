package clan.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ClanFlagTest {

    @Test
    void fromKeyReturnsCorrectFlagForExactMatch() {
        assertEquals(ClanFlag.PVP, ClanFlag.fromKey("PVP"));
        assertEquals(ClanFlag.FRIENDLY_FIRE, ClanFlag.fromKey("FRIENDLY_FIRE"));
        assertEquals(ClanFlag.EXPLOSIONS, ClanFlag.fromKey("EXPLOSIONS"));
        assertEquals(ClanFlag.MONSTER_SPAWNING, ClanFlag.fromKey("MONSTER_SPAWNING"));
        assertEquals(ClanFlag.ANIMAL_SPAWNING, ClanFlag.fromKey("ANIMAL_SPAWNING"));
    }

    @Test
    void fromKeyIsCaseInsensitive() {
        assertEquals(ClanFlag.PVP, ClanFlag.fromKey("pvp"));
        assertEquals(ClanFlag.PVP, ClanFlag.fromKey("Pvp"));
        assertEquals(ClanFlag.FRIENDLY_FIRE, ClanFlag.fromKey("friendly_fire"));
        assertEquals(ClanFlag.EXPLOSIONS, ClanFlag.fromKey("explosions"));
    }

    @Test
    void fromKeyReturnsNullForUnknownKey() {
        assertNull(ClanFlag.fromKey("UNKNOWN"));
        assertNull(ClanFlag.fromKey(""));
        assertNull(ClanFlag.fromKey("pvp_extra"));
    }

    @Test
    void getKeyReturnsExpectedValue() {
        assertEquals("PVP", ClanFlag.PVP.getKey());
        assertEquals("FRIENDLY_FIRE", ClanFlag.FRIENDLY_FIRE.getKey());
        assertEquals("EXPLOSIONS", ClanFlag.EXPLOSIONS.getKey());
        assertEquals("MONSTER_SPAWNING", ClanFlag.MONSTER_SPAWNING.getKey());
        assertEquals("ANIMAL_SPAWNING", ClanFlag.ANIMAL_SPAWNING.getKey());
    }

    @Test
    void allFlagsHaveNonNullNonEmptyKeys() {
        for (ClanFlag flag : ClanFlag.values()) {
            assertNotNull(flag.getKey());
            assertFalse(flag.getKey().isEmpty());
        }
    }

    @Test
    void enumValuesContainExpectedCount() {
        assertEquals(5, ClanFlag.values().length);
    }
}
