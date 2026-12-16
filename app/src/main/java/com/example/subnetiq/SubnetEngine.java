package com.example.subnetiq;

import java.util.Random;

public class SubnetEngine {

    public static final int DRILL_MIN_CIDR = 24;
    public static final int DRILL_MAX_CIDR = 30;

    public static class ParsedSubnet {
        public final long rawIpLong;
        public final int cidr;
        public final long maskLong;
        public final long networkLong;
        public final long broadcastLong;
        public final boolean aligned;
        public final long usableHosts;

        public ParsedSubnet(long rawIpLong, int cidr, long maskLong,
                            long networkLong, long broadcastLong,
                            boolean aligned, long usableHosts) {
            this.rawIpLong = rawIpLong;
            this.cidr = cidr;
            this.maskLong = maskLong;
            this.networkLong = networkLong;
            this.broadcastLong = broadcastLong;
            this.aligned = aligned;
            this.usableHosts = usableHosts;
        }

        public String getNetworkString() {
            return longToIp(networkLong);
        }

        public String getBroadcastString() {
            return longToIp(broadcastLong);
        }

        public String getRangeSummary() {
            return getNetworkString() + " - " + getBroadcastString();
        }
    }

    // Converts IPv4 String to 32-bit unsigned long
    public static long ipToLong(String ip) {
        String[] octets = ip.trim().split("\\.");
        long result = 0;
        for (int i = 0; i < 4; i++) {
            result |= (Long.parseLong(octets[i]) << (24 - (8 * i)));
        }
        return result & 0xFFFFFFFFL;
    }

    // Converts 32-bit unsigned long back to standard dotted-decimal string
    public static String longToIp(long i) {
        return ((i >> 24) & 0xFF) + "." +
                ((i >> 16) & 0xFF) + "." +
                ((i >> 8) & 0xFF) + "." +
                (i & 0xFF);
    }

    public static long cidrToMaskLong(int cidr) {
        if (cidr <= 0) return 0L;
        if (cidr >= 32) return 0xFFFFFFFFL;
        return (0xFFFFFFFFL << (32 - cidr)) & 0xFFFFFFFFL;
    }

    public static String getSubnetMask(int cidr) {
        return longToIp(cidrToMaskLong(cidr));
    }

    public static String getNetworkId(String ip, int cidr) {
        long ipLong = ipToLong(ip);
        long maskLong = cidrToMaskLong(cidr);
        long networkLong = ipLong & maskLong;
        return longToIp(networkLong);
    }

    public static String getBroadcastIp(String ip, int cidr) {
        long ipLong = ipToLong(ip);
        long maskLong = cidrToMaskLong(cidr);
        long networkLong = ipLong & maskLong;
        long broadcastLong = networkLong | (~maskLong & 0xFFFFFFFFL);
        return longToIp(broadcastLong);
    }

    public static String getFirstHost(String ip, int cidr) {
        long ipLong = ipToLong(ip);
        long maskLong = cidrToMaskLong(cidr);
        long networkLong = ipLong & maskLong;
        if (cidr >= 31) {
            return longToIp(networkLong);
        }
        return longToIp((networkLong + 1L) & 0xFFFFFFFFL);
    }

    public static String getLastHost(String ip, int cidr) {
        long ipLong = ipToLong(ip);
        long maskLong = cidrToMaskLong(cidr);
        long networkLong = ipLong & maskLong;
        long broadcastLong = networkLong | (~maskLong & 0xFFFFFFFFL);
        if (cidr >= 31) {
            return longToIp(broadcastLong);
        }
        return longToIp((broadcastLong - 1L) & 0xFFFFFFFFL);
    }

    public static int getBlockSize(int cidr) {
        if (cidr >= 24 && cidr <= 32) {
            return 1 << (32 - cidr);
        }
        return getInterestingOctetBlockSize(cidr);
    }

    /**
     * Returns the interesting-octet block size increment for any valid CIDR (0..32).
     * For /24../32 this matches 2^(32-cidr) (256, 128, 64, 32, 16, 8, 4, 2, 1).
     */
    public static int getInterestingOctetBlockSize(int cidr) {
        if (cidr >= 32) return 1;
        if (cidr <= 0) return 256;
        int rem = (32 - cidr) % 8;
        return (rem == 0) ? 256 : (1 << rem);
    }

    public static long getUsableHosts(int cidr) {
        if (cidr <= 0) return (1L << 32) - 2L;
        if (cidr <= 30) return (1L << (32 - cidr)) - 2L;
        if (cidr == 31) return 2L;
        return 1L;
    }

    /**
     * For standard broadcast LANs, /31 and /32 cannot serve multi-host LAN segments.
     */
    public static long getLanUsableHosts(int cidr) {
        if (cidr < 0 || cidr > 30) return 0L;
        return (1L << (32 - cidr)) - 2L;
    }

    public static boolean isValidContiguousMask(long maskLong) {
        long unsignedMask = maskLong & 0xFFFFFFFFL;
        long inverted = (~unsignedMask) & 0xFFFFFFFFL;
        return (inverted & (inverted + 1L)) == 0L;
    }

    /**
     * Converts a 32-bit mask to its CIDR prefix length, or -1 if the bits are non-contiguous.
     */
    public static int maskLongToCidr(long maskLong) {
        if (!isValidContiguousMask(maskLong)) {
            return -1;
        }
        return Long.bitCount(maskLong & 0xFFFFFFFFL);
    }

    public static boolean isValidIpv4(String ip) {
        if (ip == null) return false;
        String trimmed = ip.trim();
        if (trimmed.isEmpty() || trimmed.startsWith(".") || trimmed.endsWith(".")) {
            return false;
        }
        String[] parts = trimmed.split("\\.", -1);
        if (parts.length != 4) return false;
        for (String part : parts) {
            if (part.isEmpty() || part.length() > 3) return false;
            if (part.length() > 1 && part.startsWith("0")) return false;
            for (int i = 0; i < part.length(); i++) {
                if (!Character.isDigit(part.charAt(i))) return false;
            }
            int val = Integer.parseInt(part);
            if (val < 0 || val > 255) return false;
        }
        return true;
    }

    /**
     * Parses a CIDR string such as "192.168.1.0/26". Returns null if invalid.
     */
    public static ParsedSubnet parseCidrNotation(String input) {
        if (input == null) return null;
        String trimmed = input.trim().replace(" ", "");
        String[] parts = trimmed.split("/", -1);
        if (parts.length != 2) return null;
        if (!isValidIpv4(parts[0])) return null;
        if (parts[1].isEmpty() || parts[1].length() > 2) return null;
        for (int i = 0; i < parts[1].length(); i++) {
            if (!Character.isDigit(parts[1].charAt(i))) return null;
        }
        int cidr = Integer.parseInt(parts[1]);
        if (cidr < 0 || cidr > 32) return null;

        long rawIp = ipToLong(parts[0]);
        long mask = cidrToMaskLong(cidr);
        long network = rawIp & mask;
        long broadcast = network | (~mask & 0xFFFFFFFFL);
        boolean aligned = (rawIp == network);
        long usable = getLanUsableHosts(cidr);
        return new ParsedSubnet(rawIp, cidr, mask, network, broadcast, aligned, usable);
    }

    /**
     * 32-bit bitwise subnet overlap detection:
     * Two subnets overlap iff one's network falls inside the other's prefix mask
     * (equivalently startA <= endB && startB <= endA).
     */
    public static boolean subnetsOverlap(long netA, long maskA, long netB, long maskB) {
        long aNet = netA & maskA;
        long bNet = netB & maskB;
        return ((aNet & maskB) == bNet) || ((bNet & maskA) == aNet);
    }

    public static boolean isSubnetWithinBase(ParsedSubnet sub, ParsedSubnet base) {
        if (sub == null || base == null) return false;
        return sub.cidr >= base.cidr
                && sub.networkLong >= base.networkLong
                && sub.broadcastLong <= base.broadcastLong;
    }

    /**
     * Suggests the tightest standard LAN CIDR prefix (/1../30) that fits requiredHosts.
     */
    public static int getRecommendedCidrForHosts(int requiredHosts) {
        for (int cidr = 30; cidr >= 1; cidr--) {
            if (getLanUsableHosts(cidr) >= requiredHosts) {
                return cidr;
            }
        }
        return 24;
    }

    /**
     * Generates a targeted bitwise hint for the first incorrect field in Rapid Drill.
     */
    public static String getTargetedHint(String fieldKey, String ip, int cidr) {
        String mask = getSubnetMask(cidr);
        int blockSize = getBlockSize(cidr);
        String networkId = getNetworkId(ip, cidr);
        String firstHost = getFirstHost(ip, cidr);
        String lastHost = getLastHost(ip, cidr);
        String broadcastIp = getBroadcastIp(ip, cidr);

        int lastOctetIp = (int) (ipToLong(ip) & 0xFFL);
        int lastOctetMask = (int) (cidrToMaskLong(cidr) & 0xFFL);
        int lastOctetNet = (int) (ipToLong(networkId) & 0xFFL);
        int remBits = Math.max(0, cidr - 24);

        switch (fieldKey) {
            case "mask":
                return "Subnet Mask (/" + cidr + "): " + remBits + " borrowed bit"
                        + (remBits == 1 ? "" : "s") + " in the 4th octet gives ."
                        + lastOctetMask + " -> " + mask + ".";
            case "block":
                return "Block Size: Subtract the 4th mask octet from 256: 256 - "
                        + lastOctetMask + " = " + blockSize
                        + " (2^(32-" + cidr + ") = " + blockSize + ").";
            case "network":
                return "Network ID: Largest multiple of " + blockSize + " <= " + lastOctetIp
                        + " is " + lastOctetNet + " -> " + networkId + ".";
            case "first":
                return "First Host: Add 1 to the Network ID (" + networkId
                        + " + 1) -> " + firstHost + ".";
            case "last":
                return "Last Host: Subtract 1 from the Broadcast IP (" + broadcastIp
                        + " - 1) -> " + lastHost + ".";
            case "broadcast":
                return "Broadcast IP: Start from Network ID and add (Block Size - 1): ."
                        + lastOctetNet + " + " + (blockSize - 1) + " -> " + broadcastIp + ".";
            default:
                return "Verify each field using Block Size " + blockSize
                        + " (Network " + networkId + " to Broadcast " + broadcastIp + ").";
        }
    }

    /**
     * Intelligent Tutoring System Logic (legacy streak-based entry point).
     * Strictly bounded to /24 through /30 (never /31 or /32) for standard 6-field drills.
     */
    public static int getAdaptiveCidrDifficulty(int correctStreak) {
        return getCidrForTier(getTierForStreak(correctStreak));
    }

    public static final int MIN_TIER = 1;
    public static final int MAX_TIER = 5;
    /** Flowchart: "Streak >= 3 consecutive" -> promote one tier. */
    public static final int PROMOTE_AFTER_CORRECT = 3;
    /** Flowchart: "Demote tier if 2 fails in a row". */
    public static final int DEMOTE_AFTER_WRONG = 2;

    /** Picks a drill CIDR for a stored difficulty tier, always within /24..../30. */
    public static int getCidrForTier(int tier) {
        Random rand = new Random();
        int cidr;
        switch (Math.max(MIN_TIER, Math.min(MAX_TIER, tier))) {
            case 1: cidr = 24 + rand.nextInt(2); break;   // /24, /25
            case 2: cidr = 26 + rand.nextInt(2); break;   // /26, /27
            case 3: cidr = 28 + rand.nextInt(2); break;   // /28, /29
            case 4: cidr = 29 + rand.nextInt(2); break;   // /29, /30
            default: cidr = DRILL_MIN_CIDR + rand.nextInt(DRILL_MAX_CIDR - DRILL_MIN_CIDR + 1);
        }
        return Math.max(DRILL_MIN_CIDR, Math.min(DRILL_MAX_CIDR, cidr));
    }

    /**
     * Applies one graded drill result to the adaptive state, following the System Flowchart:
     * correct -> streak++, wrong-streak reset, promote every 3 consecutive correct (max Tier 5);
     * wrong   -> streak reset, wrong-streak++, demote one tier after 2 consecutive wrong (min Tier 1).
     *
     * @return {newTier, newCorrectStreak, newWrongStreak}
     */
    public static int[] applyAdaptiveOutcome(int tier, int correctStreak, int wrongStreak, boolean isCorrect) {
        int t = Math.max(MIN_TIER, Math.min(MAX_TIER, tier));
        if (isCorrect) {
            int s = correctStreak + 1;
            if (s % PROMOTE_AFTER_CORRECT == 0 && t < MAX_TIER) t++;
            return new int[]{t, s, 0};
        }
        int w = wrongStreak + 1;
        if (w >= DEMOTE_AFTER_WRONG) {
            t = Math.max(MIN_TIER, t - 1);
            w = 0;
        }
        return new int[]{t, 0, w};
    }

    public static int getTierForStreak(int streak) {
        if (streak >= 15) return 5;
        if (streak >= 10) return 4;
        if (streak >= 6) return 3;
        if (streak >= 3) return 2;
        return 1;
    }
}
