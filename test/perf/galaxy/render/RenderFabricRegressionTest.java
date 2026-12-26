package perf.galaxy.render;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Future;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import perf.galaxy.render.fabric.BatchBuilder;
import perf.galaxy.render.fabric.BatchKey;
import perf.galaxy.render.fabric.ClipRect;
import perf.galaxy.render.fabric.ClipStage;
import perf.galaxy.render.fabric.CommandGraph;
import perf.galaxy.render.fabric.GLFacade;
import perf.galaxy.render.fabric.GlCallSiteTransformer;
import perf.galaxy.render.fabric.GlConstants;
import perf.galaxy.render.fabric.GlSubset;
import perf.galaxy.render.fabric.ImmediateCapture;
import perf.galaxy.render.fabric.Mesh;
import perf.galaxy.render.fabric.RawGlSink;
import perf.galaxy.render.fabric.RecordingBackend;
import perf.galaxy.render.fabric.RenderBackend;
import perf.galaxy.render.fabric.RenderBatch;
import perf.galaxy.render.fabric.RenderCommand;
import perf.galaxy.render.fabric.RenderFabric;
import perf.galaxy.render.fabric.RenderPipeline;
import perf.galaxy.render.fabric.ShadowState;
import perf.galaxy.render.fabric.Vertex;
import perf.galaxy.test.TestRunner;

/** Offline tests for the Render Fabric skeleton (no game, no native GL/Vulkan). */
public final class RenderFabricRegressionTest {
    private static final float EPS = 1e-4f;

    private RenderFabricRegressionTest() { }

    public static void register(TestRunner runner) {
        runner.run("render-fabric-shadow-state", RenderFabricRegressionTest::testShadowState);
        runner.run("render-fabric-shadow-matrix", RenderFabricRegressionTest::testMatrixStack);
        runner.run("render-fabric-clip", RenderFabricRegressionTest::testClipping);
        runner.run("render-fabric-capture", RenderFabricRegressionTest::testImmediateCapture);
        runner.run("render-fabric-facade-flush", RenderFabricRegressionTest::testFacadeFlush);
        runner.run("render-fabric-batching", RenderFabricRegressionTest::testBatching);
        runner.run("render-fabric-scissor", RenderFabricRegressionTest::testScissorClip);
        runner.run("render-fabric-passthrough", RenderFabricRegressionTest::testUnsupportedPassthrough);
        runner.run("render-fabric-backend-fallback", RenderFabricRegressionTest::testBackendFallback);
        runner.run("render-fabric-pipeline", RenderFabricRegressionTest::testPipeline);
        runner.run("render-fabric-asm-rewrite", RenderFabricRegressionTest::testAsmRewrite);
        runner.run("render-fabric-asm-exclusions", RenderFabricRegressionTest::testAsmExclusions);
        RenderFabricPhase1Test.register(runner);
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

    private static Mesh quad(float minX, float minY, float maxX, float maxY) {
        Vertex[] v = {
            new Vertex(minX, minY, 0f, 0f, 1f, 1f, 1f, 1f),
            new Vertex(maxX, minY, 1f, 0f, 1f, 1f, 1f, 1f),
            new Vertex(maxX, maxY, 1f, 1f, 1f, 1f, 1f, 1f),
            new Vertex(minX, maxY, 0f, 1f, 1f, 1f, 1f, 1f)
        };
        ImmediateCapture capture = new ImmediateCapture();
        capture.begin(GlConstants.GL_QUADS);
        capture.color4f(1f, 1f, 1f, 1f);
        for (int i = 0; i < v.length; i++) {
            capture.texCoord2f(v[i].u, v[i].v);
            capture.vertex2f(v[i].x, v[i].y);
        }
        Mesh mesh = capture.end();
        require(mesh != null && mesh.triangleCount() == 2, "quad should produce 2 triangles");
        return mesh;
    }

    private static void testShadowState() {
        ShadowState state = new ShadowState();
        require(state.isDepthMask(), "depth mask default true");
        require(!state.isEnabled(GlConstants.GL_BLEND), "blend default off");
        require(state.getBoundTexture() == 0, "texture default 0");
        state.enable(GlConstants.GL_BLEND);
        state.blendFunc(GlConstants.GL_SRC_ALPHA, GlConstants.GL_ONE_MINUS_SRC_ALPHA);
        state.depthMask(false);
        state.colorMask(true, false, true, false);
        state.scissor(1, 2, 30, 40);
        state.viewport(5, 6, 320, 200);
        state.clearColor(0.25f, 0.5f, 0.75f, 1f);
        require(state.isEnabled(GlConstants.GL_BLEND), "blend enabled");
        require(state.getBlendSrc() == GlConstants.GL_SRC_ALPHA, "blend src");
        require(state.getBlendDst() == GlConstants.GL_ONE_MINUS_SRC_ALPHA, "blend dst");
        require(!state.isDepthMask(), "depth mask updated");
        boolean[] mask = state.getColorMask();
        require(!mask[1] && mask[0] && mask[2] && !mask[3], "color mask updated");
        require(state.getScissorWidth() == 30 && state.getViewportHeight() == 200, "viewport/scissor");
        int a = state.genTexture();
        int b = state.genTexture();
        require(a == 1 && b == 2, "texture ids should be unique");
        state.bindTexture(GlConstants.GL_TEXTURE_2D, b);
        require(state.getBoundTexture() == b, "bound texture");
        state.deleteTexture(b);
        require(state.getBoundTexture() == 0, "deleted bound texture resets");
        state.texParameteri(GlConstants.GL_TEXTURE_2D, 0x2801, 9729);
        require(Integer.valueOf(9729).equals(state.getTexParameter(GlConstants.GL_TEXTURE_2D, 0x2801)), "texture parameter recorded");
        state.texEnvi(GlConstants.GL_TEXTURE_2D, 0x2200, 0x2100);
        require(state.getLastTexEnvMode() == 0x2100, "tex env mode recorded");
        require(Integer.valueOf(0x2100).equals(state.getTexEnvMode(GlConstants.GL_TEXTURE_2D, 0x2200)), "tex env map recorded");
        state.blendFuncSeparate(GlConstants.GL_SRC_ALPHA, GlConstants.GL_ONE_MINUS_SRC_ALPHA, GlConstants.GL_ONE, GlConstants.GL_ONE);
        require(state.getBlendSrcAlpha() == GlConstants.GL_ONE && state.getBlendDstAlpha() == GlConstants.GL_ONE, "separate alpha factors tracked");
        ShadowState copy = state.copy();
        require(Integer.valueOf(9729).equals(copy.getTexParameter(GlConstants.GL_TEXTURE_2D, 0x2801)), "copy inherits texture parameters");
        require(copy.getBlendSrcAlpha() == GlConstants.GL_ONE && copy.getBlendDstAlpha() == GlConstants.GL_ONE, "copy inherits alpha factors");
        state.disable(GlConstants.GL_BLEND);
        state.blendFunc(GlConstants.GL_ZERO, GlConstants.GL_ONE);
        require(copy.isEnabled(GlConstants.GL_BLEND), "copy independent of capability changes");
        require(copy.getBlendSrc() == GlConstants.GL_SRC_ALPHA, "copy independent of blend changes");
        state.reset();
        require(state.isDepthMask() && !state.isEnabled(GlConstants.GL_BLEND), "reset restores defaults");
    }

    private static void testMatrixStack() {
        ShadowState state = new ShadowState();
        state.matrixMode(GlConstants.GL_PROJECTION);
        state.ortho(0d, 800d, 600d, 0d, -1d, 1d);
        float[] p0 = state.currentMatrix().transform(0f, 0f, 0f);
        float[] p1 = state.currentMatrix().transform(800f, 600f, 0f);
        near(p0[0], -1f, "ortho x0");
        near(p0[1], 1f, "ortho y0");
        near(p1[0], 1f, "ortho x1");
        near(p1[1], -1f, "ortho y1");
        state.matrixMode(GlConstants.GL_MODELVIEW);
        state.loadIdentity();
        state.pushMatrix();
        state.translatef(10f, 20f, 0f);
        state.pushMatrix();
        state.scalef(2f, 2f, 1f);
        float[] p = state.currentMatrix().transform(1f, 1f, 0f);
        near(p[0], 12f, "scaled x");
        near(p[1], 22f, "scaled y");
        state.popMatrix();
        p = state.currentMatrix().transform(1f, 1f, 0f);
        near(p[0], 11f, "translated x");
        near(p[1], 21f, "translated y");
        state.popMatrix();
        p = state.currentMatrix().transform(1f, 1f, 0f);
        near(p[0], 1f, "restored x");
        near(p[1], 1f, "restored y");
        state.popMatrix();
        require(state.matrixStackDepth() == 1, "pop underflow is ignored");
    }

    private static void testClipping() {
        Mesh mesh = quad(0f, 0f, 10f, 10f);
        Mesh inside = ClipStage.clip(mesh, new ClipRect(0f, 0f, 100f, 100f));
        require(inside != null && inside.triangleCount() == 2, "full quad kept");
        require(ClipStage.clip(mesh, new ClipRect(20f, 20f, 5f, 5f)) == null, "outside culled");
        require(ClipStage.clip(mesh, new ClipRect(0f, 0f, 0f, 10f)) == null, "empty rect culls");
        Mesh partial = ClipStage.clip(mesh, new ClipRect(5f, 0f, 100f, 100f));
        require(partial != null && partial.triangleCount() >= 2, "partial quad clipped");
        float[] bounds = partial.bounds();
        require(bounds[0] >= 5f - EPS && bounds[2] <= 10f + EPS, "clipped bounds in rect");
        boolean interpolated = false;
        for (int i = 0; i < partial.vertexCount(); i++) {
            Vertex v = partial.vertex(i);
            if (Math.abs(v.x - 5f) < EPS && Math.abs(v.u - 0.5f) < EPS) {
                interpolated = true;
            }
        }
        require(interpolated, "clip edge interpolates texture coordinate");
    }

    private static void testImmediateCapture() {
        ImmediateCapture capture = new ImmediateCapture();
        require(!capture.begin(0x0001), "GL_LINES is not a captured 2D mode");
        require(capture.begin(GlConstants.GL_QUADS), "quads supported");
        capture.color4f(1f, 0f, 0f, 1f);
        capture.texCoord2f(0.25f, 0.75f);
        capture.vertex2f(0f, 0f);
        capture.vertex2f(1f, 0f);
        capture.vertex2f(1f, 1f);
        capture.vertex2f(0f, 1f);
        Mesh quads = capture.end();
        require(quads != null && quads.triangleCount() == 2 && quads.vertexCount() == 6, "quad conversion");
        require(Math.abs(quads.vertex(0).u - 0.25f) < EPS && quads.vertex(0).r == 1f, "vertex attributes");
        require(capture.begin(GlConstants.GL_TRIANGLE_STRIP), "strip supported");
        capture.vertex2f(0f, 0f);
        capture.vertex2f(1f, 0f);
        capture.vertex2f(0f, 1f);
        capture.vertex2f(1f, 1f);
        Mesh strip = capture.end();
        require(strip != null && strip.triangleCount() == 2, "strip conversion");
        require(capture.begin(GlConstants.GL_TRIANGLE_FAN), "fan supported");
        capture.vertex2f(0f, 0f);
        capture.vertex2f(1f, 0f);
        capture.vertex2f(1f, 1f);
        capture.vertex2f(0f, 1f);
        Mesh fan = capture.end();
        require(fan != null && fan.triangleCount() == 2, "fan conversion");
        require(capture.begin(GlConstants.GL_QUADS), "quads again");
        capture.vertex2f(0f, 0f);
        capture.vertex2f(1f, 0f);
        capture.vertex2f(1f, 1f);
        require(capture.end() == null, "incomplete quad dropped");
    }

    private static void testFacadeFlush() {
        RenderFabric fabric = RenderFabric.get();
        fabric.reset();
        RecordingRawGlSink raw = new RecordingRawGlSink();
        raw.nextTextureId = 8;
        fabric.setRawSink(raw);
        RecordingBackend backend = new RecordingBackend();
        fabric.setBackend(backend);
        fabric.enableBatching();
        fabric.viewport(0, 0, 320, 200);
        fabric.bindTexture(GlConstants.GL_TEXTURE_2D, 7);
        GLFacade.glEnable(GlConstants.GL_BLEND);
        GLFacade.glBlendFunc(GlConstants.GL_SRC_ALPHA, GlConstants.GL_ONE_MINUS_SRC_ALPHA);
        GLFacade.glClearColor(0.1f, 0.2f, 0.3f, 1f);
        GLFacade.glClear(GlConstants.GL_COLOR_BUFFER_BIT);
        drawQuadViaFacade(0f, 0f, 10f, 10f);
        require(fabric.graph().drawCount() == 1 && fabric.capturedDraws() == 1, "captured draw queued");
        require(fabric.graph().triangleCount() == 2, "triangle count queued");
        fabric.flush();
        require(fabric.graph().size() == 0, "flush clears graph");
        require(backend.batches().size() == 1, "one batch submitted");
        RenderBatch batch = backend.batches().get(0);
        require(batch.key().textureId() == 7, "batch texture key");
        require(batch.key().blendSrc() == GlConstants.GL_SRC_ALPHA, "batch blend key");
        require(batch.triangleCount() == 2, "batch triangles");
        require(backend.events().equals(List.of("clear:" + GlConstants.GL_COLOR_BUFFER_BIT, "batch:1:7", "flush")), "ordered backend events: " + backend.events());
        require(GLFacade.glGenTextures() == 8, "facade texture generation returns native id");
        require(raw.events().contains("genTextures"), "texture generation forwarded raw");
        fabric.reset();
    }

    private static void drawQuadViaFacade(float minX, float minY, float maxX, float maxY) {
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

    private static void testBatching() {
        Mesh m1 = quad(0f, 0f, 10f, 10f);
        Mesh m2 = quad(5f, 5f, 15f, 15f);
        BatchKey k1 = new BatchKey(1, GlConstants.GL_SRC_ALPHA, GlConstants.GL_ONE_MINUS_SRC_ALPHA, GlConstants.GL_ONE, GlConstants.GL_ONE, true, 0f, 0f, 100f, 100f);
        BatchKey k2 = new BatchKey(2, GlConstants.GL_SRC_ALPHA, GlConstants.GL_ONE_MINUS_SRC_ALPHA, GlConstants.GL_ONE, GlConstants.GL_ONE, true, 0f, 0f, 100f, 100f);
        List<RenderCommand> commands = List.of(
            RenderCommand.draw(m1, k1, new ClipRect(0f, 0f, 100f, 100f)),
            RenderCommand.draw(m1, k1, new ClipRect(0f, 0f, 100f, 100f)),
            RenderCommand.clear(GlConstants.GL_COLOR_BUFFER_BIT, new float[] { 0f, 0f, 0f, 1f }),
            RenderCommand.draw(m2, k2, new ClipRect(0f, 0f, 100f, 100f)),
            RenderCommand.draw(m2, k1, new ClipRect(0f, 0f, 100f, 100f))
        );
        List<RenderBatch> batches = BatchBuilder.build(commands);
        require(batches.size() == 3, "clear splits batches and key changes split: " + batches.size());
        require(batches.get(0).drawCount() == 2 && batches.get(0).instanced() && batches.get(0).instanceCount() == 2, "identical meshes become instanced batch");
        require(batches.get(1).key().textureId() == 2 && batches.get(1).drawCount() == 1, "second batch key");
        List<RenderBatch> mixed = BatchBuilder.build(List.of(RenderCommand.draw(m1, k1, new ClipRect(0f, 0f, 100f, 100f)), RenderCommand.draw(m2, k1, new ClipRect(0f, 0f, 100f, 100f))));
        require(mixed.size() == 1 && mixed.get(0).drawCount() == 2 && !mixed.get(0).instanced() && mixed.get(0).instanceCount() == 1, "different meshes merge without instancing");
        require(mixed.get(0).triangleCount() == 4 && mixed.get(0).vertexCount() == 12, "batch counts combined");
    }

    private static void testScissorClip() {
        RenderFabric fabric = RenderFabric.get();
        fabric.reset();
        RecordingRawGlSink raw = new RecordingRawGlSink();
        fabric.setRawSink(raw);
        RecordingBackend backend = new RecordingBackend();
        fabric.setBackend(backend);
        fabric.enableBatching();
        fabric.viewport(0, 0, 100, 100);
        fabric.enableCapability(GlConstants.GL_SCISSOR_TEST);
        fabric.scissor(0, 0, 100, 100);
        drawQuadViaFacade(200f, 200f, 210f, 210f);
        drawQuadViaFacade(90f, 90f, 110f, 110f);
        require(raw.events().equals(List.of("viewport", "enable", "scissor")), "state calls forward raw: " + raw.events());
        require(fabric.graph().drawCount() == 2 && fabric.droppedDraws() == 0, "conservative batch keeps geometry for native scissor clipping");
        fabric.flush();
        RenderBatch batch = backend.batches().get(0);
        require(batch.drawCount() == 2 && batch.meshes().get(0).bounds()[0] == 200f, "conservative batch preserves vertex coordinates");
        fabric.reset();
    }

    private static void testUnsupportedPassthrough() {
        RenderFabric fabric = RenderFabric.get();
        fabric.reset();
        List<String> order = new ArrayList<>();
        fabric.setBackend(new RenderBackend() {
            @Override public String name() { return "order-backend"; }
            @Override public void clear(int mask, float r, float g, float b, float a) { order.add("clear"); }
            @Override public void submit(RenderBatch batch) { order.add("batch"); }
            @Override public void flush() { order.add("flush"); }
        });
        fabric.setRawSink(new RawGlSink() {
            @Override public void rawFlush() { order.add("rawFlush"); }
            @Override public void rawBegin(int mode) { order.add("rawBegin:" + mode); }
            @Override public void rawVertex2f(float x, float y) { order.add("rawVertex"); }
            @Override public void rawEnd() { order.add("rawEnd"); }
        });
        fabric.enableBatching();
        drawQuadViaFacade(0f, 0f, 10f, 10f);
        GLFacade.glBegin(GlConstants.GL_LINES);
        GLFacade.glVertex2f(1f, 2f);
        GLFacade.glEnd();
        require(order.equals(List.of("batch", "flush", "rawFlush", "rawBegin:1", "rawVertex", "rawEnd")), "flush must precede raw passthrough: " + order);
        require(fabric.rawFlushCount() == 1 && fabric.rawPrimitiveCount() == 1, "raw counters");
        require(fabric.flushedBatches() == 1 && fabric.graph().size() == 0, "pending batch flushed");
        fabric.reset();
    }

    private static void testBackendFallback() {
        RenderFabric fabric = RenderFabric.get();
        fabric.reset();
        fabric.setBackend(new RenderBackend() {
            @Override public String name() { return "throwing"; }
            @Override public void clear(int mask, float r, float g, float b, float a) { throw new IllegalStateException("clear failed"); }
            @Override public void submit(RenderBatch batch) { throw new IllegalStateException("submit failed"); }
            @Override public void flush() { throw new IllegalStateException("flush failed"); }
        });
        List<String> rawEvents = new ArrayList<>();
        fabric.setRawSink(new RawGlSink() {
            @Override public void rawEnable(int capability) { rawEvents.add("enable:" + capability); }
            @Override public void rawClearColor(float r, float g, float b, float a) { rawEvents.add("clearColor"); }
            @Override public void rawClear(int mask) { rawEvents.add("clear:" + mask); }
            @Override public void rawBegin(int mode) { rawEvents.add("begin:" + mode); }
            @Override public void rawVertex2f(float x, float y) { rawEvents.add("vertex"); }
            @Override public void rawEnd() { rawEvents.add("end"); }
        });
        fabric.enableBatching();
        drawQuadViaFacade(0f, 0f, 10f, 10f);
        fabric.flush();
        require(!fabric.isEnabled() && fabric.fallbackCount() == 1, "backend failure disables fabric");
        require(fabric.disabledReason().startsWith("backend:IllegalStateException"), "disabled reason: " + fabric.disabledReason());
        require(fabric.graph().size() == 0, "failed flush clears graph");
        GLFacade.glEnable(GlConstants.GL_BLEND);
        GLFacade.glClearColor(1f, 2f, 3f, 4f);
        GLFacade.glClear(GlConstants.GL_COLOR_BUFFER_BIT);
        drawQuadViaFacade(0f, 0f, 10f, 10f);
        require(fabric.graph().size() == 0 && fabric.capturedDraws() == 1, "disabled fabric does not capture");
        require(rawEvents.equals(List.of("enable:" + GlConstants.GL_BLEND, "clearColor", "clear:" + GlConstants.GL_COLOR_BUFFER_BIT,
            "begin:" + GlConstants.GL_QUADS, "vertex", "vertex", "vertex", "vertex", "end")), "disabled fabric passes through raw calls: " + rawEvents);
        fabric.reset();
    }

    private static void testPipeline() {
        List<String> workerNames = new ArrayList<>();
        List<Integer> results = new ArrayList<>();
        try (RenderPipeline pipeline = new RenderPipeline("rf-test")) {
            List<Future<Integer>> futures = new ArrayList<>();
            for (int i = 0; i < 8; i++) {
                final int value = i;
                futures.add(pipeline.submit(() -> {
                    workerNames.add(Thread.currentThread().getName());
                    return value;
                }));
            }
            for (Future<Integer> future : futures) {
                results.add(future.get());
            }
        } catch (Exception failure) {
            throw new AssertionError("pipeline failed", failure);
        }
        require(results.size() == 8 && results.get(0) == 0 && results.get(7) == 7, "ordered results");
        require(workerNames.size() == 8 && workerNames.get(0).startsWith("rf-test-"), "worker thread name: " + workerNames);
        require(!workerNames.contains(Thread.currentThread().getName()), "work runs off caller thread");
    }

    private static byte[] fixtureClass(boolean withGlCalls) {
        ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        cw.visit(Opcodes.V17, Opcodes.ACC_PUBLIC, "fixture/GlCaller", null, "java/lang/Object", null);
        MethodVisitor mv = cw.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "draw", "()V", null, null);
        mv.visitCode();
        if (withGlCalls) {
            mv.visitIntInsn(Opcodes.BIPUSH, GlConstants.GL_QUADS);
            mv.visitMethodInsn(Opcodes.INVOKESTATIC, "org/lwjgl/opengl/GL11", "glBegin", "(I)V", false);
            mv.visitInsn(Opcodes.FCONST_0);
            mv.visitInsn(Opcodes.FCONST_0);
            mv.visitMethodInsn(Opcodes.INVOKESTATIC, "org/lwjgl/opengl/GL11", "glVertex2f", "(FF)V", false);
            mv.visitMethodInsn(Opcodes.INVOKESTATIC, "org/lwjgl/opengl/GL11", "glEnd", "()V", false);
            mv.visitInsn(Opcodes.ICONST_0);
            mv.visitMethodInsn(Opcodes.INVOKESTATIC, "org/lwjgl/opengl/GL20", "glUseProgram", "(I)V", false);
            mv.visitInsn(Opcodes.ICONST_0);
            mv.visitMethodInsn(Opcodes.INVOKESTATIC, "org/lwjgl/opengl/GL11", "glPushAttrib", "(I)V", false);
            mv.visitLdcInsn("x");
            mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, "java/lang/String", "length", "()I", false);
            mv.visitInsn(Opcodes.POP);
        }
        mv.visitInsn(Opcodes.RETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
        cw.visitEnd();
        return cw.toByteArray();
    }

    private static List<String> callSites(byte[] bytes) {
        List<String> calls = new ArrayList<>();
        new ClassReader(bytes).accept(new ClassVisitor(Opcodes.ASM9) {
            @Override
            public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                return new MethodVisitor(Opcodes.ASM9) {
                    @Override
                    public void visitMethodInsn(int opcode, String owner, String callName, String callDescriptor, boolean isInterface) {
                        calls.add(owner + "." + callName + callDescriptor);
                    }
                };
            }
        }, 0);
        return calls;
    }

    private static void testAsmRewrite() {
        GlCallSiteTransformer transformer = new GlCallSiteTransformer();
        byte[] original = fixtureClass(true);
        byte[] transformed = transformer.transform(null, "fixture/GlCaller", null, null, original);
        require(transformed != null && !java.util.Arrays.equals(original, transformed), "fixture should be transformed");
        List<String> calls = callSites(transformed);
        List<String> expected = List.of(
            "perf/galaxy/render/fabric/GLFacade.glBegin(I)V",
            "perf/galaxy/render/fabric/GLFacade.glVertex2f(FF)V",
            "perf/galaxy/render/fabric/GLFacade.glEnd()V",
            "perf/galaxy/render/fabric/GLFacade.flushForRaw()V",
            "org/lwjgl/opengl/GL20.glUseProgram(I)V",
            "perf/galaxy/render/fabric/GLFacade.flushForRaw()V",
            "org/lwjgl/opengl/GL11.glPushAttrib(I)V",
            "java/lang/String.length()I"
        );
        require(calls.equals(expected), "rewritten call sequence: " + calls);
    }

    private static void testAsmExclusions() {
        GlCallSiteTransformer transformer = new GlCallSiteTransformer();
        require(!transformer.shouldTransform("org/lwjgl/opengl/GL11"), "LWJGL itself excluded");
        require(!transformer.shouldTransform("com/genir/renderer/Foo"), "Genir excluded");
        require(!transformer.shouldTransform("perf/galaxy/render/fabric/GLFacade"), "facade excluded");
        require(!transformer.shouldTransform("perf/galaxy/agent/GalaxyAgent"), "agent excluded");
        require(transformer.shouldTransform("data/scripts/ModGlCaller"), "mod classes are candidates");
        require(GlSubset.isGlOwner("org/lwjgl/opengl/GL11") && !GlSubset.isGlOwner("org/lwjgl/opengl/GLContext"), "GL owner classification");
        require(GlSubset.isSupported("glBegin", "(I)V") && !GlSubset.isSupported("glUseProgram", "(I)V"), "supported subset classification");
        require(transformer.transform(null, "org/lwjgl/opengl/GL11", null, null, fixtureClass(true)) == null, "excluded class returns null");
        require(transformer.transform(null, "fixture/Plain", null, null, fixtureClass(false)) == null, "class without GL calls returns null");
    }
}