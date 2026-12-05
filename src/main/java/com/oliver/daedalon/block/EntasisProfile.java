package com.oliver.daedalon.block;

import java.util.List;

/** Shared dimensions for the entasis mesh, selection and collision. */
public final class EntasisProfile {
    public static final int STRAIGHT = 0;
    public static final int MAX_TAPER_BLOCKS = 8;
    public static final int MAX_SLICE = MAX_TAPER_BLOCKS * (MAX_TAPER_BLOCKS + 1) / 2;
    public static final double FULL_RADIUS = 13.5 / 32;
    public static final double TOP_RADIUS = CapitalTransition.JOIN_DIAMETER / 2;
    public static final double PLINTH_HALF_WIDTH = 7.75 / 16;
    public static final double PLINTH_HEIGHT = 2.0 / 16;
    public static final double MOULDING_TOP = 5.0 / 16;

    public record MouldingRing(double height, double radius) { }

    // Upper envelope at full shaft width. Each variant carries the same relief
    // above its local shaft radius, so the top fillet meets the reed run exactly.
    public static final List<MouldingRing> MOULDING = List.of(
            new MouldingRing(PLINTH_HEIGHT, 7.375 / 16),
            new MouldingRing(9.0 / 64, 7.375 / 16),
            new MouldingRing(10.0 / 64, 7.625 / 16),
            new MouldingRing(11.0 / 64, 7.625 / 16),
            new MouldingRing(12.0 / 64, 7.375 / 16),
            new MouldingRing(13.0 / 64, 7.0 / 16),
            new MouldingRing(15.0 / 64, 6.875 / 16),
            new MouldingRing(16.5 / 64, 7.0 / 16),
            new MouldingRing(18.0 / 64, 7.0 / 16),
            new MouldingRing(19.0 / 64, 6.875 / 16),
            new MouldingRing(MOULDING_TOP, FULL_RADIUS));

    private static final int[] LENGTHS = new int[MAX_SLICE + 1];
    private static final int[] OFFSETS = new int[MAX_SLICE + 1];

    static {
        for (int length = 1; length <= MAX_TAPER_BLOCKS; length++) {
            for (int offset = 0; offset < length; offset++) {
                int slice = slice(length, offset);
                LENGTHS[slice] = length;
                OFFSETS[slice] = offset;
            }
        }
    }

    private EntasisProfile() { }

    /** The offset counts upwards from the start of this taper. */
    public static int slice(int taperBlocks, int offset) {
        return taperBlocks * (taperBlocks - 1) / 2 + 1 + offset;
    }

    public static boolean isTop(int slice) {
        return slice != STRAIGHT && OFFSETS[slice] + 1 == LENGTHS[slice];
    }

    public static double radius(int slice, double localY) {
        if (slice == STRAIGHT) return FULL_RADIUS;
        double progress = (OFFSETS[slice] + localY) / LENGTHS[slice];
        return FULL_RADIUS + (TOP_RADIUS - FULL_RADIUS) * progress * progress;
    }

    public static double radiusSlope(int slice, double localY) {
        if (slice == STRAIGHT) return 0;
        int length = LENGTHS[slice];
        return 2 * (TOP_RADIUS - FULL_RADIUS) * (OFFSETS[slice] + localY) / (length * length);
    }

    /** Radius at full shaft width, before the narrower variants adjust the relief. */
    public static double baseRadius(double localY) {
        if (localY < PLINTH_HEIGHT || localY > MOULDING_TOP) return 0;
        for (int i = 1; i < MOULDING.size(); i++) {
            MouldingRing upper = MOULDING.get(i);
            if (localY <= upper.height()) {
                MouldingRing lower = MOULDING.get(i - 1);
                double progress = (localY - lower.height()) / (upper.height() - lower.height());
                return lower.radius() + (upper.radius() - lower.radius()) * progress;
            }
        }
        return FULL_RADIUS;
    }
}
