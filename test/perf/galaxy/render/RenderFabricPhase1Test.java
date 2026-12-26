package perf.galaxy.render;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import perf.galaxy.render.fabric.BatchKey;
import perf.galaxy.render.fabric.FabricMode;
import perf.galaxy.render.fabric.GLFacade;
import perf.galaxy.render.fabric.GlConstants;
import perf.galaxy.render.fabric.ImmediateCapture;
import perf.galaxy.render.fabric.Mesh;
import perf.galaxy.render.fabric.RawGlSink;
import perf.galaxy.render.fabric.RawReplayBackend;
import perf.galaxy.render.fabric.RecordingBackend;
import perf.galaxy.render.fabric.RenderBackend;
import perf.galaxy.render.fabric.RenderBatch;
import perf.galaxy.render.fabric.RenderFabric;
import perf.galaxy.test.TestRunner;

/** Phase 1 offline tests: real raw forwarding contract, observer mode, conservative batch/fallback. */
public final class RenderFabricPhase1Test {
    private static final float EPS = 1e-4f;

    private RenderFabricPhase1Test() { }

    public static void register(TestRunner runner) {
        runner.run("phase1-observer-forwards-all", RenderFabricPhase1Test::testObserverForwardsAll);
        runner.run("phase1-enable-sink-and-disable", RenderFabricPhase1Test::testEnableRequiresSink);
        runner.run("phase1-conservative-barriers", RenderFabricPhase1Test::testConservativeBarriers);
        runner.run("phase1-default-replay", RenderFabricPhase1Test::testDefaultReplay);
        runner.run("phase1-raw-replay-backend", RenderFabricPhase1Test::testRawReplayBackend);
        runner.run("phase1-batch-fallback", RenderFabricPhase1Test::testBatchFallback);
        runner.run("phase1-max-pending", RenderFabricPhase1Test::testMaxPending);
        runner.run("phase1-lwjgl-sink-coverage", RenderFabricPhase1Test::testLwjglSinkCoverage);
    }

    public static void main(String[] args) {
        TestRunner runner = new TestRunner();
        register(runner);
        System.exit(runner.finish());
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static void near(float actual, float expected, String label) {
        if (Math.abs(actual - expected) > EPS) {
            throw new AssertionError(label + " expected=" + expected + " actual=" + actual);
        }
    }

    private static void drawQuad(float minX, float minY, float maxX, float maxY) {
        GLFacade.glBegin(GlConstants.GL_QUADS);
        GLFacade.glTexCoord2f(0f, 0f);
        GLFacade.glVertex2f(minX, minY);
        GLFacade.glTexCoord2f(1f, 0f);
        GLFacade.glVertex2f(maxX, minY);
        GLFacade.glTexCoord2f(1f, 1f);
        GLFacade.glVertex2f(maxX, maxY);
        GLFacade.glTexCoord2f(0f, 1f);
        GLFacade.glVertex2f(minX, maxY);
        GLFacade.glEnd();
    }

    private static void testObserverForwardsAll() {
        RenderFabric fabric = RenderFabric.get();
        fabric.reset();
        RecordingRawGlSink raw = new RecordingRawGlSink();
        raw.nextTextureId = 17;
        fabric.setRawSink(raw);
        fabric.enableObserver();
        require(fabric.mode() == FabricMode.OBSERVER && fabric.isEnabled(), "observer mode enabled");
        GLFacade.glEnable(GlConstants.GL_BLEND);
        GLFacade.glBlendFunc(GlConstants.GL_SRC_ALPHA, GlConstants.GL_ONE_MINUS_SRC_ALPHA);
        GLFacade.glBlendFuncSeparate(GlConstants.GL_SRC_ALPHA, GlConstants.GL_ONE_MINUS_SRC_ALPHA, GlConstants.GL_ONE, GlConstants.GL_ONE);
        GLFacade.glDisable(GlConstants.GL_BLEND);
        GLFacade.glDepthMask(false);
        GLFacade.glColorMask(true, false, true, true);
        GLFacade.glScissor(1, 2, 3, 4);
        GLFacade.glViewport(0, 0, 320, 200);
        GLFacade.glClearColor(0.1f, 0.2f, 0.3f, 1f);
        GLFacade.glClear(GlConstants.GL_COLOR_BUFFER_BIT);
        GLFacade.glMatrixMode(GlConstants.GL_PROJECTION);
        GLFacade.glLoadIdentity();
        GLFacade.glPushMatrix();
        GLFacade.glTranslatef(1f, 2f, 0f);
        GLFacade.glRotatef(30f, 0f, 0f, 1f);
        GLFacade.glScalef(2f, 2f, 1f);
        GLFacade.glOrtho(0d, 320d, 200d, 0d, -1d, 1d);
        GLFacade.glPopMatrix();
        GLFacade.glMatrixMode(GlConstants.GL_MODELVIEW);
        GLFacade.glBindTexture(GlConstants.GL_TEXTURE_2D, 5);
        int id = GLFacade.glGenTextures();
        require(id == 17, "observer genTextures returns raw id");
        GLFacade.glDeleteTextures(id);
        GLFacade.glTexParameteri(GlConstants.GL_TEXTURE_2D, 0x2801, 9729);
        GLFacade.glTexEnvi(GlConstants.GL_TEXTURE_2D, 0x2200, 0x2100);
        GLFacade.glBegin(GlConstants.GL_QUADS);
        GLFacade.glTexCoord2f(0f, 0f);
        GLFacade.glVertex2f(0f, 0f);
        GLFacade.glTexCoord2f(1f, 0f);
        GLFacade.glVertex2f(10f, 0f);
        GLFacade.glTexCoord2f(1f, 1f);
        GLFacade.glVertex2f(10f, 10f);
        GLFacade.glTexCoord2f(0f, 1f);
        GLFacade.glVertex2f(0f, 10f);
        GLFacade.glEnd();
        GLFacade.glColor3f(1f, 0f, 0f);
        GLFacade.glBegin(GlConstants.GL_TRIANGLES);
        for (int i = 0; i < 3; i++) {
            GLFacade.glColor4f(0.5f, 0.25f, 0.75f, 1f);
            GLFacade.glTexCoord4f(0.25f, 0.75f, 0f, 1f);
            GLFacade.glVertex3f(i, 2f, 3f);
        }
        GLFacade.glEnd();
        GLFacade.glBegin(GlConstants.GL_LINES);
        GLFacade.glVertex2f(1f, 2f);
        GLFacade.glEnd();
        GLFacade.flushForRaw();
        List<String> expected = List.of("enable", "blendFunc", "blendFuncSeparate", "disable", "depthMask", "colorMask",
            "scissor", "viewport", "clearColor", "clear", "matrixMode", "loadIdentity", "pushMatrix", "translatef",
            "rotatef", "scalef", "ortho", "popMatrix", "matrixMode", "bindTexture", "genTextures", "deleteTextures",
            "texParameteri", "texEnvi", "begin", "texCoord2f", "vertex2f", "texCoord2f", "vertex2f", "texCoord2f",
            "vertex2f", "texCoord2f", "vertex2f", "end", "color3f", "begin", "color4f", "texCoord4f", "vertex3f",
            "color4f", "texCoord4f", "vertex3f", "color4f", "texCoord4f", "vertex3f", "end", "begin", "vertex2f",
            "end", "rawFlush");
        require(raw.events().equals(expected), "observer must forward every call in order: " + raw.events());
        require(fabric.calls() == raw.events().size(), "observer counts all calls: " + fabric.calls());
        require(fabric.rawCalls() == raw.events().size() - 1, "observer raw call count: " + fabric.rawCalls());
        require(fabric.capturedDraws() == 2, "observer counts supported draws: " + fabric.capturedDraws());
        require(fabric.flushedBatches() == 2, "observer counts would-be flush barriers: " + fabric.flushedBatches());
        require(fabric.rawPrimitiveCount() == 3 && fabric.rawFlushCount() == 1, "observer primitive/flush counters");
        require(fabric.fallbackCount() == 0 && fabric.graph().size() == 0, "observer does not capture or fallback");
        require(!fabric.state().isEnabled(GlConstants.GL_BLEND) && !fabric.state().isDepthMask(), "observer shadow state");
        require(fabric.state().getBoundTexture() == 5, "observer bound texture");
        require(Integer.valueOf(0x2100).equals(fabric.state().getTexEnvMode(GlConstants.GL_TEXTURE_2D, 0x2200)), "observer texEnv shadow");
        near(fabric.state().getCurrentColor()[0], 0.5f, "observer current color r");
        near(fabric.state().getCurrentTexCoord()[0], 0.25f, "observer current texcoord s");
        fabric.reset();
    }

    private static void testEnableRequiresSink() {
        RenderFabric fabric = RenderFabric.get();
        fabric.reset();
        require(fabric.mode() == FabricMode.OFF && !fabric.isEnabled(), "default off");
        fabric.enableObserver();
        require(!fabric.isEnabled() && "raw-sink-missing".equals(fabric.disabledReason()), "observer refuses missing sink");
        fabric.enableBatching();
        require(!fabric.isEnabled() && "raw-sink-missing".equals(fabric.disabledReason()), "batch refuses missing sink");
        RecordingRawGlSink raw = new RecordingRawGlSink();
        fabric.setRawSink(raw);
        fabric.enableObserver();
        require(fabric.isEnabled() && fabric.mode() == FabricMode.OBSERVER, "observer enables with sink");
        GLFacade.glEnable(GlConstants.GL_BLEND);
        fabric.disable("manual");
        require(!fabric.isEnabled() && fabric.mode() == FabricMode.OFF && fabric.fallbackCount() == 1, "disable falls back to raw");
        GLFacade.glDisable(GlConstants.GL_BLEND);
        require(raw.events().equals(List.of("enable", "disable")), "raw passthrough after disable: " + raw.events());
        fabric.reset();
    }

    private static void testConservativeBarriers() {
        RenderFabric fabric = RenderFabric.get();
        fabric.reset();
        List<String> log = new ArrayList<>();
        RecordingRawGlSink raw = new RecordingRawGlSink(log);
        fabric.setRawSink(raw);
        fabric.setBackend(new RenderBackend() {
            @Override public String name() { return "log-backend"; }
            @Override public void clear(int mask, float r, float g, float b, float a) { log.add("backend:clear"); }
            @Override public void submit(RenderBatch batch) { log.add("backend:batch:" + batch.drawCount()); }
            @Override public void flush() { log.add("backend:flush"); }
        });
        fabric.enableBatching();
        drawQuad(0f, 0f, 10f, 10f);
        drawQuad(20f, 0f, 30f, 10f);
        require(log.isEmpty(), "captured primitives wait for barrier: " + log);
        require(fabric.graph().drawCount() == 2 && fabric.capturedDraws() == 2, "two draws captured");
        GLFacade.glTranslatef(5f, 0f, 0f);
        require(log.equals(List.of("backend:batch:2", "backend:flush", "translatef")), "state barrier flushes before raw state: " + log);
        require(fabric.graph().size() == 0 && fabric.flushedBatches() == 1 && fabric.rawCalls() == 1, "barrier stats");
        near(fabric.state().currentMatrix().transform(1f, 1f, 0f)[0], 6f, "shadow matrix after barrier");
        drawQuad(50f, 50f, 60f, 60f);
        GLFacade.glClear(GlConstants.GL_COLOR_BUFFER_BIT);
        GLFacade.flushForRaw();
        List<String> expected = List.of("backend:batch:2", "backend:flush", "translatef", "backend:batch:1", "backend:clear",
            "backend:flush", "rawFlush");
        require(log.equals(expected), "clear/flushForRaw order: " + log);
        require(fabric.flushedBatches() == 2 && fabric.rawFlushCount() == 1 && fabric.graph().size() == 0, "flush barrier stats");
        fabric.reset();
    }

    private static void testDefaultReplay() {
        RenderFabric fabric = RenderFabric.get();
        fabric.reset();
        RecordingRawGlSink raw = new RecordingRawGlSink();
        fabric.setRawSink(raw);
        fabric.enableBatching();
        require(fabric.backend() instanceof RawReplayBackend && "raw-replay".equals(fabric.backend().name()), "default batch backend is raw replay");
        drawQuad(0f, 0f, 10f, 10f);
        fabric.flush();
        List<String> events = raw.events();
        require(events.size() == 21 && "begin".equals(events.get(0)) && "rawFlush".equals(events.get(20)), "replayed quad wire size: " + events);
        int colors = 0;
        int verts = 0;
        for (String event : events) {
            if ("color4f".equals(event)) colors++;
            if ("vertex3f".equals(event)) verts++;
        }
        require(colors == 6 && verts == 6, "replayed six vertices: " + events);
        require(fabric.capturedDraws() == 1 && fabric.flushedBatches() == 1 && fabric.rawFlushCount() == 0, "replay batch stats");
        fabric.reset();
    }

    private static void testRawReplayBackend() {
        List<String> log = new ArrayList<>();
        RawGlSink sink = new RawGlSink() {
            @Override public void rawClearColor(float r, float g, float b, float a) { log.add("clearColor:" + r + "," + g + "," + b + "," + a); }
            @Override public void rawClear(int mask) { log.add("clear:" + mask); }
            @Override public void rawBegin(int mode) { log.add("begin:" + mode); }
            @Override public void rawColor4f(float r, float g, float b, float a) { log.add("color:" + r + "," + g + "," + b + "," + a); }
            @Override public void rawTexCoord2f(float s, float t) { log.add("tex:" + s + "," + t); }
            @Override public void rawVertex3f(float x, float y, float z) { log.add("vertex:" + x + "," + y + "," + z); }
            @Override public void rawEnd() { log.add("end"); }
            @Override public void rawFlush() { log.add("flush"); }
        };
        ImmediateCapture capture = new ImmediateCapture();
        require(capture.begin(GlConstants.GL_TRIANGLES), "capture triangles");
        capture.color4f(0.25f, 0.5f, 0.75f, 1f);
        capture.texCoord2f(0.125f, 0.875f);
        for (int i = 0; i < 3; i++) {
            capture.vertex3f(1f + i, 2f, 3f);
        }
        Mesh mesh = capture.end();
        require(mesh != null && mesh.vertex(0).z == 3f, "capture preserves z");
        BatchKey key = new BatchKey(7, GlConstants.GL_ONE, GlConstants.GL_ZERO, GlConstants.GL_ONE, GlConstants.GL_ZERO, true, 0f, 0f, 0f, 0f);
        RenderBatch batch = new RenderBatch(key, List.of(mesh));
        RawReplayBackend backend = new RawReplayBackend(sink);
        require("raw-replay".equals(backend.name()), "replay backend name");
        backend.clear(GlConstants.GL_COLOR_BUFFER_BIT, 0.1f, 0.2f, 0.3f, 0.4f);
        backend.submit(batch);
        backend.flush();
        List<String> expected = new ArrayList<>();
        expected.add("clearColor:0.1,0.2,0.3,0.4");
        expected.add("clear:" + GlConstants.GL_COLOR_BUFFER_BIT);
        expected.add("begin:" + GlConstants.GL_TRIANGLES);
        for (int i = 0; i < 3; i++) {
            expected.add("color:0.25,0.5,0.75,1.0");
            expected.add("tex:0.125,0.875");
            expected.add("vertex:" + (1f + i) + ",2.0,3.0");
        }
        expected.add("end");
        expected.add("flush");
        require(log.equals(expected), "replay calls: " + log);
    }

    private static void testBatchFallback() {
        RenderFabric fabric = RenderFabric.get();
        fabric.reset();
        RecordingRawGlSink raw = new RecordingRawGlSink();
        fabric.setRawSink(raw);
        fabric.setBackend(new RenderBackend() {
            @Override public String name() { return "throwing"; }
            @Override public void clear(int mask, float r, float g, float b, float a) { throw new IllegalStateException("clear failed"); }
            @Override public void submit(RenderBatch batch) { throw new IllegalStateException("submit failed"); }
            @Override public void flush() { throw new IllegalStateException("flush failed"); }
        });
        fabric.enableBatching();
        drawQuad(0f, 0f, 10f, 10f);
        GLFacade.glTranslatef(5f, 0f, 0f);
        require(fabric.mode() == FabricMode.OFF && !fabric.isEnabled() && fabric.fallbackCount() == 1, "batch backend failure falls back");
        require(fabric.disabledReason().startsWith("backend:IllegalStateException"), "fallback reason: " + fabric.disabledReason());
        require(fabric.graph().size() == 0 && fabric.capturedDraws() == 1, "failed batch cleared");
        require(raw.events().equals(List.of("translatef")), "state call still forwarded raw after fallback: " + raw.events());
        raw.events().clear();
        drawQuad(1f, 2f, 3f, 4f);
        require(raw.events().equals(List.of("begin", "texCoord2f", "vertex2f", "texCoord2f", "vertex2f", "texCoord2f",
            "vertex2f", "texCoord2f", "vertex2f", "end")), "subsequent draws pass through raw: " + raw.events());
        require(fabric.capturedDraws() == 1 && fabric.graph().size() == 0, "no capture after fallback");
        fabric.reset();
    }

    private static void testMaxPending() {
        RenderFabric fabric = RenderFabric.get();
        fabric.reset();
        RecordingRawGlSink raw = new RecordingRawGlSink();
        fabric.setRawSink(raw);
        RecordingBackend backend = new RecordingBackend();
        fabric.setBackend(backend);
        fabric.enableBatching();
        fabric.setMaxPendingDraws(2);
        drawQuad(0f, 0f, 1f, 1f);
        require(fabric.graph().drawCount() == 1 && backend.batches().isEmpty(), "under limit stays queued");
        drawQuad(2f, 0f, 3f, 1f);
        require(fabric.graph().size() == 0 && backend.batches().size() == 1 && backend.batches().get(0).drawCount() == 2, "limit flushes pending batch");
        drawQuad(4f, 0f, 5f, 1f);
        fabric.flush();
        require(backend.batches().size() == 2 && backend.batches().get(1).drawCount() == 1, "second batch flushed");
        require(fabric.flushedBatches() == 2 && raw.events().isEmpty(), "max-pending stats and no raw draw");
        fabric.reset();
    }

    private static byte[] resourceBytes(String name) {
        try (InputStream in = RenderFabricPhase1Test.class.getResourceAsStream(name)) {
            if (in == null) {
                throw new AssertionError("missing resource: " + name);
            }
            return in.readAllBytes();
        } catch (IOException failure) {
            throw new AssertionError("cannot read resource: " + name, failure);
        }
    }

    private static void testLwjglSinkCoverage() {
        Map<String, String> calls = new HashMap<>();
        new ClassReader(resourceBytes("/perf/galaxy/render/fabric/LwjglRawGlSink.class")).accept(new ClassVisitor(Opcodes.ASM9) {
            @Override
            public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                return new MethodVisitor(Opcodes.ASM9) {
                    @Override
                    public void visitMethodInsn(int opcode, String owner, String callName, String callDescriptor, boolean isInterface) {
                        calls.merge(name, owner + "." + callName + callDescriptor, (a, b) -> a + ";" + b);
                    }
                };
            }
        }, 0);
        Map<String, String> expected = new HashMap<>();
        expected.put("rawBegin", "org/lwjgl/opengl/GL11.glBegin(I)V");
        expected.put("rawEnd", "org/lwjgl/opengl/GL11.glEnd()V");
        expected.put("rawVertex2f", "org/lwjgl/opengl/GL11.glVertex2f(FF)V");
        expected.put("rawVertex3f", "org/lwjgl/opengl/GL11.glVertex3f(FFF)V");
        expected.put("rawTexCoord2f", "org/lwjgl/opengl/GL11.glTexCoord2f(FF)V");
        expected.put("rawTexCoord4f", "org/lwjgl/opengl/GL11.glTexCoord4f(FFFF)V");
        expected.put("rawColor3f", "org/lwjgl/opengl/GL11.glColor3f(FFF)V");
        expected.put("rawColor4f", "org/lwjgl/opengl/GL11.glColor4f(FFFF)V");
        expected.put("rawEnable", "org/lwjgl/opengl/GL11.glEnable(I)V");
        expected.put("rawDisable", "org/lwjgl/opengl/GL11.glDisable(I)V");
        expected.put("rawBlendFunc", "org/lwjgl/opengl/GL11.glBlendFunc(II)V");
        expected.put("rawBlendFuncSeparate", "org/lwjgl/opengl/GL14.glBlendFuncSeparate(IIII)V");
        expected.put("rawDepthMask", "org/lwjgl/opengl/GL11.glDepthMask(Z)V");
        expected.put("rawColorMask", "org/lwjgl/opengl/GL11.glColorMask(ZZZZ)V");
        expected.put("rawScissor", "org/lwjgl/opengl/GL11.glScissor(IIII)V");
        expected.put("rawViewport", "org/lwjgl/opengl/GL11.glViewport(IIII)V");
        expected.put("rawClearColor", "org/lwjgl/opengl/GL11.glClearColor(FFFF)V");
        expected.put("rawClear", "org/lwjgl/opengl/GL11.glClear(I)V");
        expected.put("rawMatrixMode", "org/lwjgl/opengl/GL11.glMatrixMode(I)V");
        expected.put("rawLoadIdentity", "org/lwjgl/opengl/GL11.glLoadIdentity()V");
        expected.put("rawPushMatrix", "org/lwjgl/opengl/GL11.glPushMatrix()V");
        expected.put("rawPopMatrix", "org/lwjgl/opengl/GL11.glPopMatrix()V");
        expected.put("rawTranslatef", "org/lwjgl/opengl/GL11.glTranslatef(FFF)V");
        expected.put("rawRotatef", "org/lwjgl/opengl/GL11.glRotatef(FFFF)V");
        expected.put("rawScalef", "org/lwjgl/opengl/GL11.glScalef(FFF)V");
        expected.put("rawOrtho", "org/lwjgl/opengl/GL11.glOrtho(DDDDDD)V");
        expected.put("rawBindTexture", "org/lwjgl/opengl/GL11.glBindTexture(II)V");
        expected.put("rawGenTextures", "org/lwjgl/opengl/GL11.glGenTextures()I");
        expected.put("rawDeleteTextures", "org/lwjgl/opengl/GL11.glDeleteTextures(I)V");
        expected.put("rawTexParameteri", "org/lwjgl/opengl/GL11.glTexParameteri(III)V");
        expected.put("rawTexEnvi", "org/lwjgl/opengl/GL11.glTexEnvi(III)V");
        expected.put("rawFlush", "org/lwjgl/opengl/GL11.glFlush()V");
        int matched = 0;
        for (Map.Entry<String, String> entry : expected.entrySet()) {
            String actual = calls.get(entry.getKey());
            if (actual != null && actual.contains(entry.getValue())) {
                matched++;
            } else {
                throw new AssertionError("missing LWJGL forward for " + entry.getKey() + ": expected=" + entry.getValue() + " actual=" + actual);
            }
        }
        require(expected.size() == 32 && matched == 32, "all 31 facade sinks plus rawFlush map to LWJGL: " + matched + "/" + expected.size());
    }
}