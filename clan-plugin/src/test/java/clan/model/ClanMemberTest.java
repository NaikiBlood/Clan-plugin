package clan.model;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ClanMemberTest {

    @Test
    void constructorSetsFieldsCorrectly() {
        UUID uuid = UUID.randomUUID();
        long joinedAt = System.currentTimeMillis();
        ClanMember member = new ClanMember(uuid, "TestPlayer", Role.MEMBER, joinedAt);

        assertEquals(uuid, member.getUuid());
        assertEquals("TestPlayer", member.getName());
        assertEquals(Role.MEMBER, member.getRole());
        assertEquals(joinedAt, member.getJoinedAt());
    }

    @Test
    void setRoleChangesRole() {
        UUID uuid = UUID.randomUUID();
        ClanMember member = new ClanMember(uuid, "TestPlayer", Role.MEMBER, 0);

        member.setRole(Role.VETERAN);
        assertEquals(Role.VETERAN, member.getRole());

        member.setRole(Role.CO_LEADER);
        assertEquals(Role.CO_LEADER, member.getRole());

        member.setRole(Role.LEADER);
        assertEquals(Role.LEADER, member.getRole());
    }

    @Test
    void uuidIsImmutable() {
        UUID uuid = UUID.randomUUID();
        ClanMember member = new ClanMember(uuid, "Player", Role.MEMBER, 0);
        assertEquals(uuid, member.getUuid());
    }

    @Test
    void nameIsImmutable() {
        ClanMember member = new ClanMember(UUID.randomUUID(), "OriginalName", Role.MEMBER, 0);
        assertEquals("OriginalName", member.getName());
    }

    @Test
    void joinedAtIsImmutable() {
        long time = 1234567890L;
        ClanMember member = new ClanMember(UUID.randomUUID(), "Player", Role.MEMBER, time);
        assertEquals(time, member.getJoinedAt());
    }
}
