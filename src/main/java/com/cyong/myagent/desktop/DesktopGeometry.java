package com.cyong.myagent.desktop;

import java.util.Comparator;
import java.util.List;

/** Screen coordinates can be negative; all geometry uses the selected screen's visual bounds. */
final class DesktopGeometry {
    private DesktopGeometry() { }
    record Bounds(double x, double y, double width, double height) {
        double right() { return x + width; }
        double bottom() { return y + height; }
    }
    record Position(double x, double y) { }
    enum Edge { LEFT, RIGHT, TOP, BOTTOM }

    static Bounds screenFor(Bounds window, List<Bounds> screens) {
        if (screens.isEmpty()) throw new IllegalArgumentException("At least one screen is required");
        return screens.stream().max(Comparator.<Bounds>comparingDouble(screen -> overlap(window, screen))
                .thenComparingDouble(screen -> -distance(window, screen))).orElseThrow();
    }

    private static double overlap(Bounds a, Bounds b) {
        return Math.max(0, Math.min(a.right(), b.right()) - Math.max(a.x(), b.x()))
                * Math.max(0, Math.min(a.bottom(), b.bottom()) - Math.max(a.y(), b.y()));
    }

    private static double distance(Bounds window, Bounds screen) {
        double cx = window.x() + window.width() / 2, cy = window.y() + window.height() / 2;
        double dx = cx - clamp(cx, screen.x(), screen.right());
        double dy = cy - clamp(cy, screen.y(), screen.bottom());
        return dx * dx + dy * dy;
    }

    static Edge snapEdge(Bounds window, Bounds screen, double threshold) {
        double[] gaps = { Math.max(0, window.x() - screen.x()),
                Math.max(0, screen.right() - window.right()), Math.max(0, window.y() - screen.y()),
                Math.max(0, screen.bottom() - window.bottom()) };
        int nearest = 0;
        for (int i = 1; i < gaps.length; i++) if (gaps[i] < gaps[nearest]) nearest = i;
        return gaps[nearest] <= threshold ? Edge.values()[nearest] : null;
    }

    static Position dock(Bounds window, Bounds screen, Edge edge, double size, boolean retracted) {
        double inset = retracted ? -size / 2 : 0;
        double x = clamp(window.x(), screen.x(), screen.right() - size);
        double y = clamp(window.y(), screen.y(), screen.bottom() - size);
        return switch (edge) {
            case LEFT -> new Position(screen.x() + inset, y);
            case RIGHT -> new Position(screen.right() - size - inset, y);
            case TOP -> new Position(x, screen.y() + inset);
            case BOTTOM -> new Position(x, screen.bottom() - size - inset);
        };
    }

    static Position restore(Bounds window, Bounds screen, Edge edge, double size, double margin) {
        double x = clamp(window.x(), screen.x() + margin, screen.right() - size - margin);
        double y = clamp(window.y(), screen.y() + margin, screen.bottom() - size - margin);
        return switch (edge) {
            case LEFT -> new Position(screen.x() + margin, y);
            case RIGHT -> new Position(screen.right() - size - margin, y);
            case TOP -> new Position(x, screen.y() + margin);
            case BOTTOM -> new Position(x, screen.bottom() - size - margin);
        };
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(Math.max(min, max), value));
    }
}
