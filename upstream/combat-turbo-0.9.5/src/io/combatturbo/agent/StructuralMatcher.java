/*
 * Decompiled with CFR 0.152.
 */
package io.combatturbo.agent;

import io.combatturbo.shaded.org.objectweb.asm.tree.AbstractInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.ClassNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.FieldInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.MethodInsnNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.MethodNode;
import java.util.Arrays;
import java.util.List;

public final class StructuralMatcher {
    private StructuralMatcher() {
    }

    public static List<MethodNode> methods(ClassNode classNode, String string) {
        return classNode.methods.stream().filter(methodNode -> methodNode.desc.equals(string)).toList();
    }

    public static long calls(MethodNode methodNode, int n, String string, String string2, String string3) {
        long l = 0L;
        for (AbstractInsnNode abstractInsnNode : methodNode.instructions) {
            MethodInsnNode methodInsnNode;
            if (!(abstractInsnNode instanceof MethodInsnNode) || (methodInsnNode = (MethodInsnNode)abstractInsnNode).getOpcode() != n || !methodInsnNode.owner.equals(string) || !methodInsnNode.name.equals(string2) || !methodInsnNode.desc.equals(string3)) continue;
            ++l;
        }
        return l;
    }

    public static long fields(MethodNode methodNode, int n, String string, String string2, String string3) {
        long l = 0L;
        for (AbstractInsnNode abstractInsnNode : methodNode.instructions) {
            FieldInsnNode fieldInsnNode;
            if (!(abstractInsnNode instanceof FieldInsnNode) || (fieldInsnNode = (FieldInsnNode)abstractInsnNode).getOpcode() != n || !fieldInsnNode.owner.equals(string) || !fieldInsnNode.name.equals(string2) || !fieldInsnNode.desc.equals(string3)) continue;
            ++l;
        }
        return l;
    }

    public static long windows(MethodNode methodNode, int ... nArray) {
        if (nArray.length == 0) {
            throw new IllegalArgumentException("empty window");
        }
        int[] nArray2 = Arrays.stream(methodNode.instructions.toArray()).mapToInt(AbstractInsnNode::getOpcode).filter(n -> n >= 0).toArray();
        long l = 0L;
        int n2 = 0;
        while (n2 + nArray.length <= nArray2.length) {
            block4: {
                for (int i = 0; i < nArray.length; ++i) {
                    if (nArray2[n2 + i] == nArray[i]) {
                        continue;
                    }
                    break block4;
                }
                ++l;
            }
            ++n2;
        }
        return l;
    }
}

