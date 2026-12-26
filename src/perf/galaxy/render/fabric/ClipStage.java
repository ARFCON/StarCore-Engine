package perf.galaxy.render.fabric;

import java.util.ArrayList;
import java.util.List;

/** Sutherland-Hodgman clipping against an axis-aligned ClipRect. */
public final class ClipStage {
    private ClipStage() { }

    public static Mesh clip(Mesh mesh, ClipRect rect) {
        if (mesh == null || rect == null || rect.isEmpty()) {
            return null;
        }
        float[] bounds = mesh.bounds();
        if (!rect.intersects(bounds[0], bounds[1], bounds[2], bounds[3])) {
            return null;
        }
        List<Vertex> out = new ArrayList<>();
        for (int t = 0; t < mesh.triangleCount(); t++) {
            List<Vertex> poly = new ArrayList<>();
            poly.add(mesh.vertex(t * 3));
            poly.add(mesh.vertex(t * 3 + 1));
            poly.add(mesh.vertex(t * 3 + 2));
            poly = clipPlane(poly, rect.x, 0, true);
            poly = clipPlane(poly, rect.maxX(), 0, false);
            poly = clipPlane(poly, rect.y, 1, true);
            poly = clipPlane(poly, rect.maxY(), 1, false);
            if (poly.size() < 3) {
                continue;
            }
            Vertex first = poly.get(0);
            for (int i = 1; i + 1 < poly.size(); i++) {
                out.add(first);
                out.add(poly.get(i));
                out.add(poly.get(i + 1));
            }
        }
        if (out.isEmpty()) {
            return null;
        }
        return new Mesh(out.toArray(new Vertex[0]));
    }

    private static List<Vertex> clipPlane(List<Vertex> input, float limit, int axis, boolean keepGreater) {
        List<Vertex> out = new ArrayList<>();
        if (input.isEmpty()) {
            return out;
        }
        Vertex previous = input.get(input.size() - 1);
        boolean previousInside = inside(previous, limit, axis, keepGreater);
        for (Vertex current : input) {
            boolean currentInside = inside(current, limit, axis, keepGreater);
            if (currentInside != previousInside) {
                out.add(intersect(previous, current, limit, axis));
            }
            if (currentInside) {
                out.add(current);
            }
            previous = current;
            previousInside = currentInside;
        }
        return out;
    }

    private static boolean inside(Vertex v, float limit, int axis, boolean keepGreater) {
        float value = axis == 0 ? v.x : v.y;
        return keepGreater ? value >= limit : value <= limit;
    }

    private static Vertex intersect(Vertex a, Vertex b, float limit, int axis) {
        float av = axis == 0 ? a.x : a.y;
        float bv = axis == 0 ? b.x : b.y;
        float delta = bv - av;
        float t = Math.abs(delta) < 1e-9f ? 0f : (limit - av) / delta;
        t = Math.max(0f, Math.min(1f, t));
        return a.lerp(b, t);
    }
}
