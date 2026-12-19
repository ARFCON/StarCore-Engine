package perf.galaxy.agent;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/** Adds a membership version to FleetData (SSOptimizer FleetDataMembershipVersionMixin). */
public final class FleetMembershipVersionPatcher {
    private static final String OWNER = "com/fs/starfarer/campaign/fleet/FleetData";
    private static final String BRIDGE = "perf/galaxy/fleet/FleetMembershipVersionBridge";
    private static final String FIELD = "ssoptimizer$membershipVersion";
    private static final Set<String> MUTATORS = new HashSet<String>(Arrays.asList(
            "addFleetMember(ILcom/fs/starfarer/campaign/fleet/FleetMember;)V",
            "addFleetMember(Lcom/fs/starfarer/campaign/fleet/FleetMember;)V",
            "addFleetMember(Lcom/fs/starfarer/api/fleet/FleetMemberAPI;)V",
            "addFleetMember(Ljava/lang/String;)Lcom/fs/starfarer/api/fleet/FleetMemberAPI;",
            "removeFleetMember(Lcom/fs/starfarer/api/fleet/FleetMemberAPI;)V",
            "removeFleetMemberAtIndex(I)V",
            "removeFleetMemberAndCollapseSlot(Lcom/fs/starfarer/campaign/fleet/FleetMember;)V",
            "removeFleetMemberAndDoNotCollapseSlot(Lcom/fs/starfarer/campaign/fleet/FleetMember;)V",
            "insertFleetMemberAtIndex(Lcom/fs/starfarer/campaign/fleet/FleetMember;I)V",
            "setFleetMemberAtIndex(Lcom/fs/starfarer/campaign/fleet/FleetMember;I)V",
            "swapMembers(Lcom/fs/starfarer/campaign/fleet/FleetMember;Lcom/fs/starfarer/campaign/fleet/FleetMember;)V",
            "clear()V", "clear(Z)V",
            "sort()V", "sort(Lcom/fs/starfarer/api/combat/ShipAPI$HullSize;)V",
            "sortToMatchOrder(Ljava/util/List;)V",
            "syncIfNeeded()V", "readResolve()Ljava/lang/Object;",
            "clone()Lcom/fs/starfarer/campaign/fleet/FleetData;", "clone()Ljava/lang/Object;"));

    private FleetMembershipVersionPatcher() {
    }

    public static byte[] patch(byte[] classfileBuffer) {
        ClassReader reader = new ClassReader(classfileBuffer);
        if (!OWNER.equals(reader.getClassName())) return null;
        ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS);
        reader.accept(new ClassVisitor(Opcodes.ASM9, writer) {
            private boolean hasField;
            private boolean hasGet;
            private boolean hasBump;
            @Override
            public void visit(int version, int access, String name, String signature, String superName, String[] interfaces) {
                boolean present = false;
                for (String itf : interfaces) if (BRIDGE.equals(itf)) present = true;
                String[] next = interfaces;
                if (!present) { next = Arrays.copyOf(interfaces, interfaces.length + 1); next[interfaces.length] = BRIDGE; }
                super.visit(version, access, name, signature, superName, next);
            }
            @Override
            public org.objectweb.asm.FieldVisitor visitField(int access, String name, String desc, String sig, Object value) {
                if (FIELD.equals(name)) hasField = true;
                return super.visitField(access, name, desc, sig, value);
            }
            @Override
            public MethodVisitor visitMethod(int access, String name, String desc, String sig, String[] exceptions) {
                String key = name + desc;
                if ("ssoptimizer$getMembershipVersion".equals(name) && "()I".equals(desc)) hasGet = true;
                if ("ssoptimizer$bumpMembershipVersion".equals(name) && "()V".equals(desc)) hasBump = true;
                MethodVisitor delegate = super.visitMethod(access, name, desc, sig, exceptions);
                if (!MUTATORS.contains(key)) return delegate;
                return new MethodVisitor(Opcodes.ASM9, delegate) {
                    @Override
                    public void visitInsn(int opcode) {
                        if (opcode >= Opcodes.IRETURN && opcode <= Opcodes.RETURN) {
                            emitBump(mv);
                        }
                        super.visitInsn(opcode);
                    }
                };
            }
            @Override
            public void visitEnd() {
                if (!hasField) super.visitField(Opcodes.ACC_PRIVATE | Opcodes.ACC_TRANSIENT, FIELD, "I", null, null).visitEnd();
                if (!hasGet) {
                    MethodVisitor m = super.visitMethod(Opcodes.ACC_PUBLIC, "ssoptimizer$getMembershipVersion", "()I", null, null);
                    m.visitCode(); m.visitVarInsn(Opcodes.ALOAD, 0); m.visitFieldInsn(Opcodes.GETFIELD, OWNER, FIELD, "I");
                    m.visitInsn(Opcodes.IRETURN); m.visitMaxs(0, 0); m.visitEnd();
                }
                if (!hasBump) {
                    MethodVisitor m = super.visitMethod(Opcodes.ACC_PUBLIC, "ssoptimizer$bumpMembershipVersion", "()V", null, null);
                    m.visitCode(); emitBump(m); m.visitInsn(Opcodes.RETURN); m.visitMaxs(0, 0); m.visitEnd();
                }
                super.visitEnd();
            }
        }, 0);
        return writer.toByteArray();
    }

    private static void emitBump(MethodVisitor mv) {
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitInsn(Opcodes.DUP);
        mv.visitFieldInsn(Opcodes.GETFIELD, OWNER, FIELD, "I");
        mv.visitInsn(Opcodes.ICONST_1);
        mv.visitInsn(Opcodes.IADD);
        mv.visitFieldInsn(Opcodes.PUTFIELD, OWNER, FIELD, "I");
    }
}
