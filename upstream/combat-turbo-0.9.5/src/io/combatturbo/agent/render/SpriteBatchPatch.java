/*
 * Decompiled with CFR 0.152.
 */
package io.combatturbo.agent.render;

import io.combatturbo.agent.CombatPatch;
import io.combatturbo.agent.MatchPlan;
import io.combatturbo.agent.render.ParticlePatch;
import io.combatturbo.agent.render.SpriteHooks;
import io.combatturbo.agent.render.SpriteScopePatch;
import io.combatturbo.shaded.org.objectweb.asm.ClassReader;
import io.combatturbo.shaded.org.objectweb.asm.ClassWriter;
import io.combatturbo.shaded.org.objectweb.asm.tree.AbstractInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.ClassNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.FieldInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.InsnList;
import io.combatturbo.shaded.org.objectweb.asm.tree.InsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.JumpInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.LabelNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.MethodInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.MethodNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.VarInsnNode;
import java.io.IOException;
import java.io.InputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;

public final class SpriteBatchPatch
implements CombatPatch {
    static final String SPRITE = "com/fs/graphics/Sprite";
    static final String HOOK = "io/combatturbo/agent/render/SpriteHooks";
    static final String BATCH = "io/combatturbo/agent/render/RenderBatch";
    private static final String REGION = "(FFFFFFZ)V";
    static final String ORIGINAL_SPRITE = "66a9a78732daa717fc73d998cef3effa7dbe269f52d636d0c9a16db712de895c";
    private static final String ORIGINAL_TEXTURE = "cd0ea5af5210bfa62fab24e41903388e04109e9c1a83493f9db8e0f16fcc91a1";
    private static final String ORIGINAL_WRAP = "6e4de1d3f60f1dcbc8dba19d0e4c123c59e5b7ccf8099380d70d06ec52ab6883";

    static boolean same(ClassNode classNode, String string) {
        if (classNode == null) {
            return false;
        }
        ClassWriter classWriter = new ClassWriter(0);
        classNode.accept(classWriter);
        ClassWriter classWriter2 = new ClassWriter(0);
        new ClassReader(classWriter.toByteArray()).accept(classWriter2, 6);
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(classWriter2.toByteArray())).equals(string);
        }
        catch (NoSuchAlgorithmException noSuchAlgorithmException) {
            return false;
        }
    }

    @Override
    public String id() {
        return "render-sprite-batch";
    }

    @Override
    public String description() {
        return "adjacent fixed-function Sprite quads inside audited renderer scopes";
    }

    @Override
    public boolean defaultEnabled() {
        return false;
    }

    @Override
    public boolean targetCandidateFilter(String string) {
        return string.equals(SPRITE) || SpriteScopePatch.target(string) || ParticlePatch.target(string);
    }

    static MethodNode method(ClassNode classNode, String string, String string2) {
        for (MethodNode methodNode : classNode.methods) {
            if (!methodNode.name.equals(string) || !methodNode.desc.equals(string2)) continue;
            return methodNode;
        }
        return null;
    }

    static MethodInsnNode call(String string, String string2, String string3) {
        return new MethodInsnNode(184, string, string2, string3, false);
    }

    private static boolean shape(MethodNode methodNode) {
        if (methodNode == null || !methodNode.tryCatchBlocks.isEmpty()) {
            return false;
        }
        ArrayList<String> arrayList = new ArrayList<String>();
        for (AbstractInsnNode abstractInsnNode : methodNode.instructions) {
            if (!(abstractInsnNode instanceof MethodInsnNode)) continue;
            MethodInsnNode methodInsnNode = (MethodInsnNode)abstractInsnNode;
            if (!methodInsnNode.owner.equals("org/lwjgl/opengl/GL11")) continue;
            arrayList.add(methodInsnNode.name);
        }
        return arrayList.equals(List.of("glPushMatrix", "glColor4ub", "glTranslatef", "glTranslatef", "glRotatef", "glTranslatef", "glTranslatef", "glRotatef", "glTranslatef", "glEnable", "glEnable", "glBlendFunc", "glBegin", "glTexCoord2f", "glVertex2f", "glTexCoord2f", "glVertex2f", "glTexCoord2f", "glVertex2f", "glTexCoord2f", "glVertex2f", "glEnd", "glDisable", "glPopMatrix"));
    }

    @Override
    public MatchPlan inspect(ClassNode classNode) {
        if (ParticlePatch.target(classNode.name)) {
            return ParticlePatch.shape(classNode) ? MatchPlan.hit(this.id(), "RC8 direct particle quad group") : MatchPlan.miss("particle shape drift");
        }
        if (SpriteScopePatch.target(classNode.name)) {
            return SpriteScopePatch.shape(classNode) ? MatchPlan.hit(this.id(), SpriteScopePatch.loop(classNode.name) ? "RC8 fixed-parent Sprite loop" : "RC8 adjacent damage-overlay draws") : MatchPlan.miss("overlay shape drift");
        }
        return classNode.name.equals(SPRITE) && SpriteBatchPatch.same(classNode, ORIGINAL_SPRITE) && SpriteBatchPatch.shape(SpriteBatchPatch.method(classNode, "render", "(FF)V")) && SpriteBatchPatch.shape(SpriteBatchPatch.method(classNode, "renderRegion", REGION)) ? MatchPlan.hit(this.id(), "RC8 Sprite render and renderRegion") : MatchPlan.miss("Sprite shape drift");
    }

    @Override
    public MatchPlan inspectDependencies(ClassLoader classLoader, ClassNode classNode, MatchPlan matchPlan) {
        if (SpriteScopePatch.target(classNode.name) && !SpriteScopePatch.dependencies(classLoader, classNode)) {
            return MatchPlan.miss("Sprite/damage non-render callees drift");
        }
        if (ParticlePatch.target(classNode.name) && !ParticlePatch.dependencies(classLoader)) {
            return MatchPlan.miss("particle dependency drift");
        }
        if (classNode.name.equals(SPRITE) && !SpriteBatchPatch.textureBinding(classLoader)) {
            return MatchPlan.miss("texture bind drift");
        }
        try {
            return Class.forName(SpriteHooks.class.getName(), false, classLoader) == SpriteHooks.class ? matchPlan : MatchPlan.miss("different bridge class");
        }
        catch (ClassNotFoundException | LinkageError throwable) {
            return MatchPlan.miss("bridge unavailable");
        }
    }

    static boolean textureBinding(ClassLoader classLoader) {
        ClassNode classNode = SpriteBatchPatch.read(classLoader, "com/fs/graphics/Object");
        if (!SpriteBatchPatch.same(classNode, ORIGINAL_TEXTURE) || !SpriteBatchPatch.same(SpriteBatchPatch.read(classLoader, "com/fs/graphics/util/B"), ORIGINAL_WRAP)) {
            return false;
        }
        for (MethodNode methodNode : classNode.methods) {
            FieldInsnNode fieldInsnNode;
            FieldInsnNode fieldInsnNode2;
            AbstractInsnNode abstractInsnNode;
            List<AbstractInsnNode> list;
            if (!methodNode.desc.equals("()V") || (list = SpriteBatchPatch.ops(methodNode)).size() != 6 || list.get(0).getOpcode() != 25 || list.get(2).getOpcode() != 25 || !((abstractInsnNode = list.get(1)) instanceof FieldInsnNode) || (fieldInsnNode2 = (FieldInsnNode)abstractInsnNode).getOpcode() != 180 || !fieldInsnNode2.name.equals("\u00f600000") || !((abstractInsnNode = list.get(3)) instanceof FieldInsnNode) || (fieldInsnNode = (FieldInsnNode)abstractInsnNode).getOpcode() != 180 || !fieldInsnNode.name.equals("\u00f400000") || !((abstractInsnNode = list.get(4)) instanceof MethodInsnNode)) continue;
            MethodInsnNode methodInsnNode = (MethodInsnNode)abstractInsnNode;
            if (!methodInsnNode.owner.equals("org/lwjgl/opengl/GL11") || !methodInsnNode.name.equals("glBindTexture") || !methodInsnNode.desc.equals("(II)V") || list.get(5).getOpcode() != 177) continue;
            return true;
        }
        return false;
    }

    /*
     * Enabled aggressive block sorting
     * Enabled unnecessary exception pruning
     * Enabled aggressive exception aggregation
     */
    static ClassNode read(ClassLoader classLoader, String string) {
        if (classLoader == null) {
            return null;
        }
        try (InputStream inputStream = classLoader.getResourceAsStream(string + ".class");){
            if (inputStream == null) {
                ClassNode classNode2 = null;
                return classNode2;
            }
            ClassNode classNode3 = new ClassNode();
            new ClassReader(inputStream).accept(classNode3, 6);
            ClassNode classNode = classNode3;
            return classNode;
        }
        catch (IOException | RuntimeException exception) {
            return null;
        }
    }

    static List<AbstractInsnNode> ops(MethodNode methodNode) {
        ArrayList<AbstractInsnNode> arrayList = new ArrayList<AbstractInsnNode>();
        for (AbstractInsnNode abstractInsnNode : methodNode.instructions) {
            if (abstractInsnNode.getOpcode() < 0) continue;
            arrayList.add(abstractInsnNode);
        }
        return arrayList;
    }

    @Override
    public void apply(ClassNode classNode, MatchPlan matchPlan) {
        if (ParticlePatch.target(classNode.name)) {
            ParticlePatch.apply(classNode);
            return;
        }
        if (SpriteScopePatch.target(classNode.name)) {
            SpriteScopePatch.apply(classNode);
            return;
        }
        SpriteBatchPatch.insert(SpriteBatchPatch.method(classNode, "render", "(FF)V"), false);
        SpriteBatchPatch.insert(SpriteBatchPatch.method(classNode, "renderRegion", REGION), true);
    }

    private static void field(InsnList insnList, String string, String string2) {
        insnList.add(new VarInsnNode(25, 0));
        insnList.add(new FieldInsnNode(180, SPRITE, string, string2));
    }

    private static void insert(MethodNode methodNode, boolean bl) {
        InsnList insnList = new InsnList();
        LabelNode labelNode = new LabelNode();
        insnList.add(SpriteBatchPatch.call(BATCH, "active", "()Z"));
        insnList.add(new JumpInsnNode(153, labelNode));
        insnList.add(new VarInsnNode(25, 0));
        SpriteBatchPatch.field(insnList, "texture", "Lcom/fs/graphics/Object;");
        SpriteBatchPatch.field(insnList, "color", "Ljava/awt/Color;");
        SpriteBatchPatch.field(insnList, "alphaMult", "F");
        SpriteBatchPatch.field(insnList, "blendSrc", "I");
        SpriteBatchPatch.field(insnList, "blendDest", "I");
        if (bl) {
            insnList.add(new VarInsnNode(21, 7));
        } else {
            SpriteBatchPatch.field(insnList, "texClamp", "Z");
        }
        insnList.add(new VarInsnNode(23, 1));
        insnList.add(new VarInsnNode(23, 2));
        SpriteBatchPatch.field(insnList, "offsetX", "I");
        SpriteBatchPatch.field(insnList, "offsetY", "I");
        for (String string : List.of("width", "height", "centerX", "centerY", "angle")) {
            SpriteBatchPatch.field(insnList, string, "F");
        }
        if (!bl) {
            SpriteBatchPatch.field(insnList, "texX", "F");
            SpriteBatchPatch.field(insnList, "texY", "F");
        }
        SpriteBatchPatch.field(insnList, "texWidth", "F");
        SpriteBatchPatch.field(insnList, "texHeight", "F");
        if (bl) {
            for (int i = 3; i <= 6; ++i) {
                insnList.add(new VarInsnNode(23, i));
            }
        }
        insnList.add(SpriteBatchPatch.call(HOOK, bl ? "region" : "render", "(Ljava/lang/Object;Ljava/lang/Object;Ljava/awt/Color;FIIZFFII" + (bl ? "FFFFFFFFFFF" : "FFFFFFFFF") + ")Z"));
        insnList.add(new JumpInsnNode(153, labelNode));
        insnList.add(new InsnNode(177));
        insnList.add(labelNode);
        methodNode.instructions.insert(insnList);
    }

    @Override
    public boolean postVerify(ClassNode classNode) {
        if (ParticlePatch.target(classNode.name)) {
            return ParticlePatch.postVerify(classNode);
        }
        if (SpriteScopePatch.loop(classNode.name)) {
            return SpriteScopePatch.loopVerified(classNode);
        }
        int n = 0;
        for (MethodNode methodNode : classNode.methods) {
            for (AbstractInsnNode abstractInsnNode : methodNode.instructions) {
                if (!(abstractInsnNode instanceof MethodInsnNode)) continue;
                MethodInsnNode methodInsnNode = (MethodInsnNode)abstractInsnNode;
                if (!methodInsnNode.owner.equals(HOOK) || !List.of("render", "region", "guardedReceiver").contains(methodInsnNode.name)) continue;
                ++n;
            }
        }
        return classNode.name.equals(SPRITE) ? n == 2 : SpriteScopePatch.target(classNode.name) && n >= 4;
    }
}

