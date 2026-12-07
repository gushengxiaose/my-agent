package com.cyong.myagent.desktop;

import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static com.cyong.myagent.desktop.DesktopGeometry.*;

class DesktopGeometryTest {
    private final Bounds primary = new Bounds(0, 0, 1920, 1040);
    private final Bounds left = new Bounds(-1600, -100, 1600, 900);
    private final Bounds right = new Bounds(1920, 0, 1280, 720);
    @Test void usesOverlapAndDoesNotSnapAnInteriorSecondaryWindow() {
        var window = new Bounds(-1200, 200, 170, 170);
        assertEquals(left, screenFor(window, List.of(primary, left, right)));
        assertNull(snapEdge(window, left, 22));
        assertEquals(right, screenFor(new Bounds(2200, 200, 170, 170), List.of(primary, left, right)));
    }
    @Test void crossingUsesLargestIntersectionAndRemovedScreenUsesNearestRemaining() {
        var crossing = new Bounds(1890, 200, 170, 170);
        assertEquals(right, screenFor(crossing, List.of(primary, right)));
        assertEquals(primary, screenFor(new Bounds(-800, 200, 76, 76), List.of(primary, right)));
    }
    @Test void allEdgesRetractOnSameScreenAndRestoreOutsideSnapZone() {
        for (var screen : List.of(primary, left, right, new Bounds(1920, -900, 1536, 864))) {
            for (var edge : Edge.values()) {
                var window = new Bounds(screen.x() + 200, screen.y() + 200, 170, 170);
                var ball = dock(window, screen, edge, 76, true);
                var restored = restore(new Bounds(ball.x(), ball.y(), 76, 76), screen, edge, 170, 46);
                var expanded = new Bounds(restored.x(), restored.y(), 170, 170);
                assertNull(snapEdge(expanded, screen, 22), screen + " " + edge);
                assertTrue(expanded.x() >= screen.x() && expanded.right() <= screen.right());
                assertTrue(expanded.y() >= screen.y() && expanded.bottom() <= screen.bottom());
            }
        }
    }
}
