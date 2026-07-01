package clan.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RoleTest {

    // ---- promote() ----

    @Test
    void promoteMemberReturnsVeteran() {
        assertEquals(Role.VETERAN, Role.MEMBER.promote());
    }

    @Test
    void promoteVeteranReturnsCoLeader() {
        assertEquals(Role.CO_LEADER, Role.VETERAN.promote());
    }

    @Test
    void promoteCoLeaderReturnsLeader() {
        assertEquals(Role.LEADER, Role.CO_LEADER.promote());
    }

    @Test
    void promoteLeaderReturnsNull() {
        assertNull(Role.LEADER.promote());
    }

    // ---- demote() ----

    @Test
    void demoteLeaderReturnsNull() {
        assertNull(Role.LEADER.demote());
    }

    @Test
    void demoteCoLeaderReturnsVeteran() {
        assertEquals(Role.VETERAN, Role.CO_LEADER.demote());
    }

    @Test
    void demoteVeteranReturnsMember() {
        assertEquals(Role.MEMBER, Role.VETERAN.demote());
    }

    @Test
    void demoteMemberReturnsNull() {
        assertNull(Role.MEMBER.demote());
    }

    // ---- hasAccess() ----

    @Test
    void leaderHasAccessToAllRoles() {
        for (Role required : Role.values()) {
            assertTrue(Role.LEADER.hasAccess(required),
                    "LEADER should have access to " + required);
        }
    }

    @Test
    void memberOnlyHasAccessToMember() {
        assertTrue(Role.MEMBER.hasAccess(Role.MEMBER));
        assertFalse(Role.MEMBER.hasAccess(Role.VETERAN));
        assertFalse(Role.MEMBER.hasAccess(Role.CO_LEADER));
        assertFalse(Role.MEMBER.hasAccess(Role.LEADER));
    }

    @Test
    void veteranHasAccessToMemberAndVeteran() {
        assertTrue(Role.VETERAN.hasAccess(Role.MEMBER));
        assertTrue(Role.VETERAN.hasAccess(Role.VETERAN));
        assertFalse(Role.VETERAN.hasAccess(Role.CO_LEADER));
        assertFalse(Role.VETERAN.hasAccess(Role.LEADER));
    }

    @Test
    void coLeaderHasAccessToMemberVeteranAndCoLeader() {
        assertTrue(Role.CO_LEADER.hasAccess(Role.MEMBER));
        assertTrue(Role.CO_LEADER.hasAccess(Role.VETERAN));
        assertTrue(Role.CO_LEADER.hasAccess(Role.CO_LEADER));
        assertFalse(Role.CO_LEADER.hasAccess(Role.LEADER));
    }

    // ---- displayName and priority ----

    @Test
    void priorityOrderIsCorrect() {
        assertTrue(Role.LEADER.getPriority() > Role.CO_LEADER.getPriority());
        assertTrue(Role.CO_LEADER.getPriority() > Role.VETERAN.getPriority());
        assertTrue(Role.VETERAN.getPriority() > Role.MEMBER.getPriority());
    }

    @Test
    void displayNamesAreNotNull() {
        for (Role role : Role.values()) {
            assertNotNull(role.getDisplayName());
            assertFalse(role.getDisplayName().isEmpty());
        }
    }

    // ---- full promote chain ----

    @Test
    void fullPromoteChainFromMemberToLeader() {
        Role current = Role.MEMBER;
        current = current.promote(); // VETERAN
        assertEquals(Role.VETERAN, current);
        current = current.promote(); // CO_LEADER
        assertEquals(Role.CO_LEADER, current);
        current = current.promote(); // LEADER
        assertEquals(Role.LEADER, current);
        assertNull(current.promote()); // no further promotion
    }

    // ---- full demote chain ----

    @Test
    void fullDemoteChainFromCoLeaderToMember() {
        Role current = Role.CO_LEADER;
        current = current.demote(); // VETERAN
        assertEquals(Role.VETERAN, current);
        current = current.demote(); // MEMBER
        assertEquals(Role.MEMBER, current);
        assertNull(current.demote()); // no further demotion
    }
}
