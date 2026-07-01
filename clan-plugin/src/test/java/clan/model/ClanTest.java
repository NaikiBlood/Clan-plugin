package clan.model;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ClanTest {

    private Clan clan;
    private UUID leaderId;

    @BeforeEach
    void setUp() {
        leaderId = UUID.randomUUID();
        clan = new Clan(1, "TestClan", "TC", "A test clan", leaderId,
                1, 0, 1000.0, System.currentTimeMillis());
    }

    // ---- Constructor / getters ----

    @Test
    void constructorSetsFieldsCorrectly() {
        assertEquals(1, clan.getId());
        assertEquals("TestClan", clan.getName());
        assertEquals("TC", clan.getTag());
        assertEquals("A test clan", clan.getDescription());
        assertEquals(leaderId, clan.getLeaderId());
        assertEquals(1, clan.getLevel());
        assertEquals(0, clan.getXp());
        assertEquals(1000.0, clan.getBalance());
        assertTrue(clan.getMembers().isEmpty());
        assertTrue(clan.getFlags().isEmpty());
    }

    // ---- Setters ----

    @Test
    void setNameUpdatesName() {
        clan.setName("NewName");
        assertEquals("NewName", clan.getName());
    }

    @Test
    void setTagUpdatesTag() {
        clan.setTag("NT");
        assertEquals("NT", clan.getTag());
    }

    @Test
    void setDescriptionUpdatesDescription() {
        clan.setDescription("New desc");
        assertEquals("New desc", clan.getDescription());
    }

    @Test
    void setLeaderIdUpdatesLeader() {
        UUID newLeader = UUID.randomUUID();
        clan.setLeaderId(newLeader);
        assertEquals(newLeader, clan.getLeaderId());
    }

    @Test
    void setLevelUpdatesLevel() {
        clan.setLevel(5);
        assertEquals(5, clan.getLevel());
    }

    @Test
    void setXpUpdatesXp() {
        clan.setXp(500);
        assertEquals(500, clan.getXp());
    }

    @Test
    void setBalanceUpdatesBalance() {
        clan.setBalance(2000.0);
        assertEquals(2000.0, clan.getBalance());
    }

    // ---- addXp ----

    @Test
    void addXpIncreasesXp() {
        clan.addXp(100);
        assertEquals(100, clan.getXp());
        clan.addXp(50);
        assertEquals(150, clan.getXp());
    }

    // ---- Balance operations ----

    @Test
    void addBalanceIncreasesBalance() {
        clan.addBalance(500.0);
        assertEquals(1500.0, clan.getBalance());
    }

    @Test
    void withdrawBalanceSucceedsWithSufficientFunds() {
        assertTrue(clan.withdrawBalance(500.0));
        assertEquals(500.0, clan.getBalance());
    }

    @Test
    void withdrawBalanceSucceedsWithExactBalance() {
        assertTrue(clan.withdrawBalance(1000.0));
        assertEquals(0.0, clan.getBalance());
    }

    @Test
    void withdrawBalanceFailsWithInsufficientFunds() {
        assertFalse(clan.withdrawBalance(1500.0));
        assertEquals(1000.0, clan.getBalance());
    }

    // ---- Member operations ----

    @Test
    void addMemberAndRetrieve() {
        UUID uuid = UUID.randomUUID();
        ClanMember member = new ClanMember(uuid, "Player1", Role.MEMBER, System.currentTimeMillis());
        clan.addMember(member);

        assertTrue(clan.hasMember(uuid));
        assertEquals(member, clan.getMember(uuid));
        assertEquals(1, clan.getMembers().size());
    }

    @Test
    void removeMemberRemovesFromMap() {
        UUID uuid = UUID.randomUUID();
        ClanMember member = new ClanMember(uuid, "Player1", Role.MEMBER, System.currentTimeMillis());
        clan.addMember(member);
        clan.removeMember(uuid);

        assertFalse(clan.hasMember(uuid));
        assertNull(clan.getMember(uuid));
        assertTrue(clan.getMembers().isEmpty());
    }

    @Test
    void hasMemberReturnsFalseForNonMember() {
        assertFalse(clan.hasMember(UUID.randomUUID()));
    }

    @Test
    void getMemberReturnsNullForNonMember() {
        assertNull(clan.getMember(UUID.randomUUID()));
    }

    @Test
    void getAllMemberUuidsReturnsAllKeys() {
        UUID u1 = UUID.randomUUID();
        UUID u2 = UUID.randomUUID();
        clan.addMember(new ClanMember(u1, "P1", Role.MEMBER, 0));
        clan.addMember(new ClanMember(u2, "P2", Role.VETERAN, 0));

        var uuids = clan.getAllMemberUuids();
        assertEquals(2, uuids.size());
        assertTrue(uuids.contains(u1));
        assertTrue(uuids.contains(u2));
    }

    @Test
    void getAllMemberUuidsReturnsNewList() {
        UUID u1 = UUID.randomUUID();
        clan.addMember(new ClanMember(u1, "P1", Role.MEMBER, 0));
        var list1 = clan.getAllMemberUuids();
        var list2 = clan.getAllMemberUuids();
        assertNotSame(list1, list2);
    }

    // ---- isLeader ----

    @Test
    void isLeaderReturnsTrueForLeader() {
        assertTrue(clan.isLeader(leaderId));
    }

    @Test
    void isLeaderReturnsFalseForNonLeader() {
        assertFalse(clan.isLeader(UUID.randomUUID()));
    }

    // ---- hasRoleOrHigher ----

    @Test
    void hasRoleOrHigherReturnsTrueWhenRoleSufficient() {
        UUID uuid = UUID.randomUUID();
        clan.addMember(new ClanMember(uuid, "Vet", Role.VETERAN, 0));
        assertTrue(clan.hasRoleOrHigher(uuid, Role.MEMBER));
        assertTrue(clan.hasRoleOrHigher(uuid, Role.VETERAN));
    }

    @Test
    void hasRoleOrHigherReturnsFalseWhenRoleInsufficient() {
        UUID uuid = UUID.randomUUID();
        clan.addMember(new ClanMember(uuid, "Mem", Role.MEMBER, 0));
        assertFalse(clan.hasRoleOrHigher(uuid, Role.VETERAN));
        assertFalse(clan.hasRoleOrHigher(uuid, Role.LEADER));
    }

    @Test
    void hasRoleOrHigherReturnsFalseForNonMember() {
        assertFalse(clan.hasRoleOrHigher(UUID.randomUUID(), Role.MEMBER));
    }

    @Test
    void leaderHasRoleOrHigherForAllRoles() {
        UUID uuid = UUID.randomUUID();
        clan.addMember(new ClanMember(uuid, "Leader", Role.LEADER, 0));
        for (Role role : Role.values()) {
            assertTrue(clan.hasRoleOrHigher(uuid, role));
        }
    }

    // ---- Flags ----

    @Test
    void setFlagEnablesFlag() {
        clan.setFlag(ClanFlag.PVP, true);
        assertTrue(clan.isFlagEnabled(ClanFlag.PVP));
    }

    @Test
    void setFlagDisablesFlag() {
        clan.setFlag(ClanFlag.PVP, true);
        clan.setFlag(ClanFlag.PVP, false);
        assertFalse(clan.isFlagEnabled(ClanFlag.PVP));
    }

    @Test
    void isFlagEnabledDefaultsFalse() {
        assertFalse(clan.isFlagEnabled(ClanFlag.FRIENDLY_FIRE));
    }

    @Test
    void multipleFlags() {
        clan.setFlag(ClanFlag.PVP, true);
        clan.setFlag(ClanFlag.EXPLOSIONS, true);
        clan.setFlag(ClanFlag.FRIENDLY_FIRE, false);

        assertTrue(clan.isFlagEnabled(ClanFlag.PVP));
        assertTrue(clan.isFlagEnabled(ClanFlag.EXPLOSIONS));
        assertFalse(clan.isFlagEnabled(ClanFlag.FRIENDLY_FIRE));
    }

    @Test
    void setFlagTwiceTrueDoesNotDuplicate() {
        clan.setFlag(ClanFlag.PVP, true);
        clan.setFlag(ClanFlag.PVP, true);
        assertTrue(clan.isFlagEnabled(ClanFlag.PVP));
        assertEquals(1, clan.getFlags().size());
    }
}
