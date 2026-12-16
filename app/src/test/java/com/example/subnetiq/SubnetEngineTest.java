package com.example.subnetiq;

import org.junit.Test;
import static org.junit.Assert.*;

public class SubnetEngineTest {

    @Test
    public void testSlash26Parameters() {
        String ip = "192.168.10.50";
        int cidr = 26;
        assertEquals("255.255.255.192", SubnetEngine.getSubnetMask(cidr));
        assertEquals(64, SubnetEngine.getBlockSize(cidr));
        assertEquals(62L, SubnetEngine.getUsableHosts(cidr));
        assertEquals("192.168.10.0", SubnetEngine.getNetworkId(ip, cidr));
        assertEquals("192.168.10.1", SubnetEngine.getFirstHost(ip, cidr));
        assertEquals("192.168.10.62", SubnetEngine.getLastHost(ip, cidr));
        assertEquals("192.168.10.63", SubnetEngine.getBroadcastIp(ip, cidr));
    }

    @Test
    public void testContiguousMaskValidation() {
        assertEquals(24, SubnetEngine.maskLongToCidr(SubnetEngine.ipToLong("255.255.255.0")));
        assertEquals(26, SubnetEngine.maskLongToCidr(SubnetEngine.ipToLong("255.255.255.192")));
        assertEquals(30, SubnetEngine.maskLongToCidr(SubnetEngine.ipToLong("255.255.255.252")));
        assertEquals(0, SubnetEngine.maskLongToCidr(SubnetEngine.ipToLong("0.0.0.0")));
        assertEquals(32, SubnetEngine.maskLongToCidr(SubnetEngine.ipToLong("255.255.255.255")));
        // Non-contiguous masks must return -1
        assertEquals(-1, SubnetEngine.maskLongToCidr(SubnetEngine.ipToLong("255.255.255.208")));
        assertEquals(-1, SubnetEngine.maskLongToCidr(SubnetEngine.ipToLong("255.0.255.0")));
    }

    @Test
    public void testTopologyBitwiseOverlapAndContainment() {
        SubnetEngine.ParsedSubnet base = SubnetEngine.parseCidrNotation("192.168.1.0/24");
        SubnetEngine.ParsedSubnet lanA = SubnetEngine.parseCidrNotation("192.168.1.0/26");   // .0-.63 (62h)
        SubnetEngine.ParsedSubnet lanB = SubnetEngine.parseCidrNotation("192.168.1.64/27");  // .64-.95 (30h)
        SubnetEngine.ParsedSubnet lanC = SubnetEngine.parseCidrNotation("192.168.1.96/28");  // .96-.111 (14h)
        SubnetEngine.ParsedSubnet overlap = SubnetEngine.parseCidrNotation("192.168.1.32/27"); // .32-.63 overlaps lanA
        SubnetEngine.ParsedSubnet outside = SubnetEngine.parseCidrNotation("192.168.2.0/28");
        SubnetEngine.ParsedSubnet unaligned = SubnetEngine.parseCidrNotation("192.168.1.50/26");

        assertNotNull(base);
        assertNotNull(lanA);
        assertNotNull(lanB);
        assertNotNull(lanC);
        assertNotNull(overlap);
        assertNotNull(outside);
        assertNotNull(unaligned);

        assertTrue(lanA.aligned);
        assertFalse(unaligned.aligned);
        assertEquals("192.168.1.0", unaligned.getNetworkString());

        assertTrue(SubnetEngine.isSubnetWithinBase(lanA, base));
        assertTrue(SubnetEngine.isSubnetWithinBase(lanB, base));
        assertTrue(SubnetEngine.isSubnetWithinBase(lanC, base));
        assertFalse(SubnetEngine.isSubnetWithinBase(outside, base));

        assertFalse(SubnetEngine.subnetsOverlap(lanA.networkLong, lanA.maskLong, lanB.networkLong, lanB.maskLong));
        assertFalse(SubnetEngine.subnetsOverlap(lanA.networkLong, lanA.maskLong, lanC.networkLong, lanC.maskLong));
        assertFalse(SubnetEngine.subnetsOverlap(lanB.networkLong, lanB.maskLong, lanC.networkLong, lanC.maskLong));
        assertTrue(SubnetEngine.subnetsOverlap(lanA.networkLong, lanA.maskLong, overlap.networkLong, overlap.maskLong));
        assertTrue(SubnetEngine.subnetsOverlap(overlap.networkLong, overlap.maskLong, lanA.networkLong, lanA.maskLong));

        assertEquals(62L, lanA.usableHosts);
        assertEquals(30L, lanB.usableHosts);
        assertEquals(14L, lanC.usableHosts);
    }

    @Test
    public void testInvalidCidrInputs() {
        assertNull(SubnetEngine.parseCidrNotation(""));
        assertNull(SubnetEngine.parseCidrNotation("192.168.1.0"));
        assertNull(SubnetEngine.parseCidrNotation("192.168.1.256/26"));
        assertNull(SubnetEngine.parseCidrNotation("192.168.1.0/33"));
        assertNull(SubnetEngine.parseCidrNotation("abc.def.1.0/24"));
        assertNull(SubnetEngine.parseCidrNotation("192.168.01.0/26"));
    }

    @Test
    public void testBlockSizeDoesNotOverflowBelow24() {
        assertEquals(256, SubnetEngine.getBlockSize(24));
        assertEquals(64, SubnetEngine.getBlockSize(26));
        assertEquals(4, SubnetEngine.getBlockSize(30));
        assertEquals(64, SubnetEngine.getBlockSize(18));
        assertEquals(256, SubnetEngine.getBlockSize(16));
        assertEquals(256, SubnetEngine.getBlockSize(0));
    }

    @Test
    public void testTargetedHintsContainExpectedValues() {
        String maskHint = SubnetEngine.getTargetedHint("mask", "192.168.10.50", 26);
        String bcastHint = SubnetEngine.getTargetedHint("broadcast", "192.168.10.50", 26);
        assertTrue(maskHint.contains("255.255.255.192"));
        assertTrue(bcastHint.contains("192.168.10.63"));
    }

    @Test
    public void testAdaptiveDrillDifficultyStrictlyWithin24To30() {
        for (int streak = 0; streak <= 25; streak++) {
            for (int iter = 0; iter < 100; iter++) {
                int cidr = SubnetEngine.getAdaptiveCidrDifficulty(streak);
                assertTrue("CIDR must be >= 24, got /" + cidr, cidr >= 24);
                assertTrue("CIDR must be <= 30 (never /31), got /" + cidr, cidr <= 30);
            }
        }
    }

    @Test
    public void testSlash29ValidForSixHostsIncludingGateway() {
        SubnetEngine.ParsedSubnet base = SubnetEngine.parseCidrNotation("10.0.0.0/24");
        SubnetEngine.ParsedSubnet lanA = SubnetEngine.parseCidrNotation("10.0.0.0/26");   // 62 usable >= 50
        SubnetEngine.ParsedSubnet lanB = SubnetEngine.parseCidrNotation("10.0.0.64/28");  // 14 usable >= 12
        SubnetEngine.ParsedSubnet lanC = SubnetEngine.parseCidrNotation("10.0.0.80/29");  // 6 usable >= 6 (incl. gateway)

        assertNotNull(base);
        assertNotNull(lanA);
        assertNotNull(lanB);
        assertNotNull(lanC);

        assertEquals(6L, lanC.usableHosts);
        assertEquals(29, SubnetEngine.getRecommendedCidrForHosts(6));
        assertTrue(SubnetEngine.isSubnetWithinBase(lanC, base));
        assertFalse(SubnetEngine.subnetsOverlap(lanA.networkLong, lanA.maskLong, lanB.networkLong, lanB.maskLong));
        assertFalse(SubnetEngine.subnetsOverlap(lanA.networkLong, lanA.maskLong, lanC.networkLong, lanC.maskLong));
        assertFalse(SubnetEngine.subnetsOverlap(lanB.networkLong, lanB.maskLong, lanC.networkLong, lanC.maskLong));
    }

    @Test
    public void testAdaptiveOutcomePromoteAndDemoteRules() {
        // 3 consecutive correct promotes Tier 1 -> Tier 2
        int[] s1 = SubnetEngine.applyAdaptiveOutcome(1, 0, 0, true);
        assertArrayEquals(new int[]{1, 1, 0}, s1);
        int[] s2 = SubnetEngine.applyAdaptiveOutcome(s1[0], s1[1], s1[2], true);
        assertArrayEquals(new int[]{1, 2, 0}, s2);
        int[] s3 = SubnetEngine.applyAdaptiveOutcome(s2[0], s2[1], s2[2], true);
        assertArrayEquals(new int[]{2, 3, 0}, s3);

        // 1 wrong answer resets streak to 0 but preserves current tier
        int[] fail1 = SubnetEngine.applyAdaptiveOutcome(3, 6, 0, false);
        assertArrayEquals(new int[]{3, 0, 1}, fail1);

        // 2 consecutive wrong answers demotes exactly 1 tier (Tier 3 -> Tier 2) and resets wrongStreak
        int[] fail2 = SubnetEngine.applyAdaptiveOutcome(fail1[0], fail1[1], fail1[2], false);
        assertArrayEquals(new int[]{2, 0, 0}, fail2);

        // Correct answer after 1 wrong resets wrongStreak to 0 without demotion
        int[] recover = SubnetEngine.applyAdaptiveOutcome(3, 0, 1, true);
        assertArrayEquals(new int[]{3, 1, 0}, recover);

        // Bounds: never below Tier 1 or above Tier 5
        int[] floorCheck = SubnetEngine.applyAdaptiveOutcome(1, 0, 1, false);
        assertArrayEquals(new int[]{1, 0, 0}, floorCheck);
        int[] ceilCheck = SubnetEngine.applyAdaptiveOutcome(5, 14, 0, true);
        assertArrayEquals(new int[]{5, 15, 0}, ceilCheck);
    }

    @Test
    public void testCidrForTierStrictlyWithin24To30() {
        for (int tier = 0; tier <= 6; tier++) {
            for (int iter = 0; iter < 100; iter++) {
                int cidr = SubnetEngine.getCidrForTier(tier);
                assertTrue("CIDR must be >= 24, got /" + cidr, cidr >= 24);
                assertTrue("CIDR must be <= 30, got /" + cidr, cidr <= 30);
            }
        }
    }
}
