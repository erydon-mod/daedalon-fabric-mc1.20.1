package com.oliver.daedalon.block;

import net.minecraft.util.StringIdentifiable;

/** Automatically fitted, shallow collars for ERYDON's non-circular columns. */
public enum CapitalTransition implements StringIdentifiable {
    NONE("none", 0.0),
    SQUARE("square", 1.0),
    GOTHIC("gothic", 14.0 / 16.0),
    SQUARE_SHAFT("square_shaft", 11.0 / 16.0),
    GOTHIC_SHAFT("gothic_shaft", 11.8496003069 / 16.0);

    public static final double HEIGHT = 2.0 / 16.0;
    public static final double JOIN_DIAMETER = 11.5 / 16.0;
    private final String id;
    private final double baseWidth;

    CapitalTransition(String id, double baseWidth) {
        this.id = id;
        this.baseWidth = baseWidth;
    }

    @Override public String asString() { return id; }
    public double baseWidth() { return baseWidth; }
    public CapitalTransitionProfile profile() { return CapitalTransitionProfile.forTransition(this); }
    public CapitalTransitionProfile profile(CapitalBlock.Size size) { return CapitalTransitionProfile.forTransition(this, size); }

    /** Loft shared by the rendered collar and its physical sections. */
    public double[][][] rings(CapitalBlock.Size size) {
        double scale = size == CapitalBlock.Size.DOUBLE ? 2 : 1;
        double centre = scale * 0.5;
        double radius = CapitalTransition.JOIN_DIAMETER * scale * 0.5;
        var profile = profile(size);
        double[][][] rings = new double[3][profile.size()][3];
        for (int i = 0; i < profile.size(); i++) {
            double angle = profile.angle(i);
            double x = Math.cos(angle), z = Math.sin(angle);
            rings[0][i] = new double[]{profile.x(i) * scale, 0, profile.z(i) * scale};
            rings[1][i] = new double[]{profile.x(i) * scale, scale / 32, profile.z(i) * scale};
            rings[2][i] = new double[]{centre + x * radius, CapitalTransition.HEIGHT * scale, centre + z * radius};
        }
        return rings;
    }
}
