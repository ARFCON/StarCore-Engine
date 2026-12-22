package io.combatturbo.agent;

import io.combatturbo.shaded.org.objectweb.asm.ClassWriter;
import java.lang.instrument.ClassFileTransformer;
import java.lang.instrument.Instrumentation;
import java.security.ProtectionDomain;

final class CflhNameVerifierProbe {
   private static final String PROBE_INTERNAL = "io/combatturbo/agent/CflhDottedProbe";
   private static final String PROBE_BINARY = "io.combatturbo.agent.CflhDottedProbe";

   private CflhNameVerifierProbe() {
   }

   static boolean isStrict(Instrumentation var0) {
      if (var0 == null) {
         return Runtime.version().feature() >= 25;
      } else {
         final byte[] var1 = buildProbeClass();
         ClassFileTransformer var2 = new ClassFileTransformer() {
            @Override
            public byte[] transform(ClassLoader var1x, String var2x, Class<?> var3, ProtectionDomain var4, byte[] var5) {
               return "io/combatturbo/agent/CflhDottedProbe".equals(var2x) ? (byte[])var1.clone() : null;
            }
         };
         var0.addTransformer(var2, false);

         boolean var4;
         try {
            class ProbeLoader extends ClassLoader {
               ProbeLoader() {
                  super(CflhNameVerifierProbe.class.getClassLoader());
               }

               Class<?> loadProbe() {
                  return this.defineClass("io.combatturbo.agent.CflhDottedProbe", var1, 0, var1.length);
               }
            }

            new ProbeLoader().loadProbe();
            return false;
         } catch (ClassFormatError var9) {
            return true;
         } catch (Throwable var10) {
            var4 = Runtime.version().feature() >= 25;
         } finally {
            var0.removeTransformer(var2);
         }

         return var4;
      }
   }

   private static byte[] buildProbeClass() {
      ClassWriter var0 = new ClassWriter(0);
      var0.visit(61, 33, "io/combatturbo/agent/CflhDottedProbe", null, "java/lang/Object", null);
      var0.visitField(2, "a.b", "I", null, null).visitEnd();
      var0.visitEnd();
      return var0.toByteArray();
   }
}
