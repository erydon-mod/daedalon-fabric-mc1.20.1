package com.oliver.daedalon.client.model;

import com.oliver.daedalon.block.CapitalTransition;
import com.oliver.daedalon.block.EntasisProfile;
import net.minecraft.util.math.Direction;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class EntasisGeometryTest {
    private static final double EPSILON = 1e-7;

    @Test
    void everyStackJoinSharesPositionNormalAndTextureCoordinates() {
        checkJoin(EntasisProfile.STRAIGHT, false, EntasisProfile.STRAIGHT);
        checkJoin(EntasisProfile.STRAIGHT, true, EntasisProfile.STRAIGHT);
        int taperStart = EntasisProfile.slice(EntasisProfile.MAX_TAPER_BLOCKS, 0);
        checkJoin(EntasisProfile.STRAIGHT, false, taperStart);
        checkJoin(EntasisProfile.STRAIGHT, true, taperStart);
        for (int length = 2; length <= EntasisProfile.MAX_TAPER_BLOCKS; length++) {
            for (int offset = 0; offset < length - 1; offset++) {
                int lower = EntasisProfile.slice(length, offset);
                int upper = EntasisProfile.slice(length, offset + 1);
                checkJoin(lower, false, upper);
                if (offset == 0) checkJoin(lower, true, upper);
            }
        }
    }

    @Test
    void allTaperLengthsEndInTheSameSealedSmoothCapitalJoin() {
        double radius = CapitalTransition.JOIN_DIAMETER * .5;
        for (int length = 1; length <= EntasisProfile.MAX_TAPER_BLOCKS; length++) {
            var faces = EntasisGeometry.build(EntasisProfile.slice(length, length - 1), length == 1);
            var rim = edge(faces, true);
            var cap = faces.stream().filter(face -> face.direction() == Direction.UP && face.a().y() == 1).toList();
            assertFalse(rim.isEmpty());
            assertFalse(cap.isEmpty());
            for (var vertex : rim) assertEquals(radius, Math.hypot(vertex.x() - .5, vertex.z() - .5), EPSILON);
            double area = 0;
            for (var face : cap) {
                assertEquals(1, face.a().y());
                assertEquals(1, face.b().y());
                assertEquals(1, face.c().y());
                assertEquals(1, face.d().y());
                double quadArea = triangleArea(face.a(), face.b(), face.c()) + triangleArea(face.a(), face.c(), face.d());
                assertTrue(quadArea > 0, "Cap must face upwards");
                area += quadArea;
            }
            int segments = rim.size() / 2;
            assertEquals(segments * radius * radius * Math.sin(2 * Math.PI / segments) / 2, area, EPSILON);
        }
    }

    private static void checkJoin(int lower, boolean base, int upper) {
        var top = edge(EntasisGeometry.build(lower, base), true);
        var bottom = edge(EntasisGeometry.build(upper, false), false);
        assertFalse(top.isEmpty());
        assertEquals(top.size(), bottom.size());
        for (int i = 0; i < top.size(); i++) {
            var a = top.get(i);
            var b = bottom.get(i);
            assertEquals(a.x(), b.x(), EPSILON);
            assertEquals(a.z(), b.z(), EPSILON);
            assertEquals(a.nx(), b.nx(), EPSILON);
            assertEquals(a.ny(), b.ny(), EPSILON);
            assertEquals(a.nz(), b.nz(), EPSILON);
            assertEquals(a.u(), b.u(), EPSILON);
            assertEquals(a.v() + 1, b.v(), EPSILON);
        }
    }

    private static List<EntasisGeometry.Vertex> edge(List<EntasisGeometry.Face> faces, boolean upper) {
        return faces.stream().filter(face -> face.direction().getAxis().isHorizontal())
                .filter(face -> upper ? face.b().y() == 1 : face.a().y() == 0)
                .flatMap(face -> upper ? Stream.of(face.b(), face.c()) : Stream.of(face.a(), face.d()))
                .toList();
    }

    private static double triangleArea(EntasisGeometry.Vertex a, EntasisGeometry.Vertex b, EntasisGeometry.Vertex c) {
        return ((b.z() - a.z()) * (c.x() - a.x()) - (b.x() - a.x()) * (c.z() - a.z())) / 2.0;
    }
}
