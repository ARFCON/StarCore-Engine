package perf.galaxy.render.fabric;

import java.util.ArrayList;
import java.util.List;

/** Captures a supported immediate-mode primitive and converts it to a triangle Mesh. */
public final class ImmediateCapture {
    private final List<Vertex> vertices = new ArrayList<>();
    private final float[] color = { 1f, 1f, 1f, 1f };
    private final float[] texCoord = { 0f, 0f };
    private int mode;
    private boolean active;

    public static boolean isSupportedMode(int glMode) {
        return glMode == GlConstants.GL_QUADS
            || glMode == GlConstants.GL_TRIANGLES
            || glMode == GlConstants.GL_TRIANGLE_STRIP
            || glMode == GlConstants.GL_TRIANGLE_FAN;
    }

    public boolean begin(int glMode) {
        return begin(glMode, null, null);
    }

    /** Begins capture seeded with the current GL color/texture-coordinate state when provided. */
    public boolean begin(int glMode, float[] initialColor, float[] initialTexCoord) {
        if (!isSupportedMode(glMode)) {
            return false;
        }
        if (active) {
            abort();
        }
        mode = glMode;
        active = true;
        vertices.clear();
        if (initialColor != null && initialColor.length >= 4) {
            System.arraycopy(initialColor, 0, color, 0, 4);
        }
        if (initialTexCoord != null && initialTexCoord.length >= 2) {
            System.arraycopy(initialTexCoord, 0, texCoord, 0, 2);
        }
        return true;
    }

    public boolean isActive() { return active; }
    public int mode() { return mode; }

    public void color3f(float r, float g, float b) {
        color[0] = r;
        color[1] = g;
        color[2] = b;
    }

    public void color4f(float r, float g, float b, float a) {
        color3f(r, g, b);
        color[3] = a;
    }

    public void texCoord2f(float s, float t) {
        texCoord[0] = s;
        texCoord[1] = t;
    }

    public void texCoord4f(float s, float t, float p, float q) {
        texCoord2f(s, t);
    }

    public void vertex2f(float x, float y) {
        vertex3f(x, y, 0f);
    }

    public void vertex3f(float x, float y, float z) {
        if (!active) {
            return;
        }
        vertices.add(new Vertex(x, y, z, texCoord[0], texCoord[1], color[0], color[1], color[2], color[3]));
    }

    public Mesh end() {
        if (!active) {
            return null;
        }
        List<Vertex> triangles = new ArrayList<>();
        if (mode == GlConstants.GL_TRIANGLES) {
            emitTriangles(vertices, triangles);
        } else if (mode == GlConstants.GL_QUADS) {
            emitQuads(vertices, triangles);
        } else if (mode == GlConstants.GL_TRIANGLE_STRIP) {
            emitStrip(vertices, triangles);
        } else if (mode == GlConstants.GL_TRIANGLE_FAN) {
            emitFan(vertices, triangles);
        }
        active = false;
        vertices.clear();
        if (triangles.isEmpty()) {
            return null;
        }
        return new Mesh(triangles.toArray(new Vertex[0]));
    }

    public void abort() {
        active = false;
        vertices.clear();
    }

    private static void emitTriangles(List<Vertex> source, List<Vertex> out) {
        for (int i = 0; i + 2 < source.size(); i += 3) {
            out.add(source.get(i));
            out.add(source.get(i + 1));
            out.add(source.get(i + 2));
        }
    }

    private static void emitQuads(List<Vertex> source, List<Vertex> out) {
        for (int i = 0; i + 3 < source.size(); i += 4) {
            Vertex a = source.get(i);
            Vertex b = source.get(i + 1);
            Vertex c = source.get(i + 2);
            Vertex d = source.get(i + 3);
            out.add(a);
            out.add(b);
            out.add(c);
            out.add(a);
            out.add(c);
            out.add(d);
        }
    }

    private static void emitStrip(List<Vertex> source, List<Vertex> out) {
        for (int i = 0; i + 2 < source.size(); i++) {
            if ((i & 1) == 0) {
                out.add(source.get(i));
                out.add(source.get(i + 1));
                out.add(source.get(i + 2));
            } else {
                out.add(source.get(i + 1));
                out.add(source.get(i));
                out.add(source.get(i + 2));
            }
        }
    }

    private static void emitFan(List<Vertex> source, List<Vertex> out) {
        for (int i = 1; i + 1 < source.size(); i++) {
            out.add(source.get(0));
            out.add(source.get(i));
            out.add(source.get(i + 1));
        }
    }
}