package io.combatturbo.agent;

import io.combatturbo.shaded.org.objectweb.asm.AnnotationVisitor;
import io.combatturbo.shaded.org.objectweb.asm.ClassReader;
import io.combatturbo.shaded.org.objectweb.asm.ClassVisitor;
import io.combatturbo.shaded.org.objectweb.asm.FieldVisitor;
import io.combatturbo.shaded.org.objectweb.asm.Handle;
import io.combatturbo.shaded.org.objectweb.asm.Label;
import io.combatturbo.shaded.org.objectweb.asm.MethodVisitor;
import io.combatturbo.shaded.org.objectweb.asm.RecordComponentVisitor;
import io.combatturbo.shaded.org.objectweb.asm.Type;
import io.combatturbo.shaded.org.objectweb.asm.TypePath;
import io.combatturbo.shaded.org.objectweb.asm.tree.ClassNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.MethodNode;
import io.combatturbo.shaded.org.objectweb.asm.tree.analysis.Analyzer;
import io.combatturbo.shaded.org.objectweb.asm.tree.analysis.AnalyzerException;
import io.combatturbo.shaded.org.objectweb.asm.tree.analysis.BasicVerifier;
import io.combatturbo.shaded.org.objectweb.asm.tree.analysis.SimpleVerifier;
import io.combatturbo.shaded.org.objectweb.asm.util.CheckClassAdapter;
import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

final class BytecodeChecks {
   static ClassNode read(byte[] var0) {
      ClassNode var1 = new ClassNode();
      new ClassReader(var0).accept(var1, 8);
      return var1;
   }

   static ClassNode verify(byte[] var0, Hierarchy var1) throws AnalyzerException {
      return verify(null, var0, var1);
   }

   static ClassNode verify(byte[] var0, byte[] var1, Hierarchy var2) throws AnalyzerException {
      Set var3 = dottedNames(var0);
      Object var4 = new CheckClassAdapter(new ClassNode(), false);
      if (!var3.isEmpty()) {
         var4 = new BytecodeChecks.SanitizePreExistingDotted((ClassVisitor)var4, var3);
      }

      new ClassReader(var1).accept((ClassVisitor)var4, 8);
      ClassNode var5 = read(var1);
      BytecodeChecks.HeaderVerifier var6 = new BytecodeChecks.HeaderVerifier(var5, var2);

      for (MethodNode var8 : var5.methods) {
         if ((var8.access & 1280) == 0) {
            new Analyzer<>(new BasicVerifier()).analyze(var5.name, var8);
            new Analyzer<>(var6).analyze(var5.name, var8);
         }
      }

      return var5;
   }

   static boolean hasDottedMemberName(byte[] var0) {
      if (var0 == null) {
         return false;
      } else {
         try {
            int var23;
            try (DataInputStream var1 = new DataInputStream(new ByteArrayInputStream(var0))) {
               if (var1.readInt() != -889275714) {
                  return true;
               }

               var1.readUnsignedShort();
               var1.readUnsignedShort();
               int var2 = var1.readUnsignedShort();
               String[] var3 = new String[var2];
               int[] var4 = null;
               int var5 = 0;

               for (int var6 = 1; var6 < var2; var6++) {
                  var23 = var1.readUnsignedByte();
                  switch (var23) {
                     case 1:
                        var3[var6] = var1.readUTF();
                        break;
                     case 2:
                     case 13:
                     case 14:
                     default:
                        return !dottedNames(var0).isEmpty();
                     case 3:
                     case 4:
                     case 9:
                     case 10:
                     case 11:
                     case 17:
                     case 18:
                        var1.readInt();
                        break;
                     case 5:
                     case 6:
                        var1.readLong();
                        var6++;
                        break;
                     case 7:
                     case 8:
                     case 16:
                     case 19:
                     case 20:
                        var1.readUnsignedShort();
                        break;
                     case 12:
                        int var8 = var1.readUnsignedShort();
                        var1.readUnsignedShort();
                        if (var4 == null) {
                           var4 = new int[16];
                        } else if (var5 == var4.length) {
                           var4 = Arrays.copyOf(var4, var4.length * 2);
                        }

                        var4[var5++] = var8;
                        break;
                     case 15:
                        var1.readUnsignedByte();
                        var1.readUnsignedShort();
                  }
               }

               for (int var19 = 0; var19 < var5; var19++) {
                  var23 = var4[var19];
                  if (var23 > 0 && var23 < var2 && var3[var23] != null && var3[var23].indexOf(46) >= 0) {
                     return true;
                  }
               }

               var1.readUnsignedShort();
               var1.readUnsignedShort();
               var1.readUnsignedShort();
               int var20 = var1.readUnsignedShort();
               skipFully(var1, var20 * 2L);

               for (int var22 = 0; var22 < 2; var22++) {
                  int var26 = var1.readUnsignedShort();

                  for (int var9 = 0; var9 < var26; var9++) {
                     var1.readUnsignedShort();
                     int var10 = var1.readUnsignedShort();
                     var1.readUnsignedShort();
                     if (var10 > 0 && var10 < var2 && var3[var10] != null && var3[var10].indexOf(46) >= 0) {
                        return true;
                     }

                     int var11 = var1.readUnsignedShort();

                     for (int var12 = 0; var12 < var11; var12++) {
                        var1.readUnsignedShort();
                        long var13 = var1.readInt() & 4294967295L;
                        skipFully(var1, var13);
                     }
                  }
               }

               var23 = 0;
            }

            return var23 != 0;
         } catch (Throwable var17) {
            return !dottedNames(var0).isEmpty();
         }
      }
   }

   private static void skipFully(DataInputStream var0, long var1) throws IOException {
      long var3 = var1;

      while (var3 > 0L) {
         long var5 = var0.skip(var3);
         if (var5 <= 0L) {
            if (var0.read() < 0) {
               throw new EOFException();
            }

            var3--;
         } else {
            var3 -= var5;
         }
      }
   }

   static Set<String> dottedNames(byte[] var0) {
      if (var0 == null) {
         return Set.of();
      } else {
         final HashSet var1 = new HashSet();
         new ClassReader(var0)
            .accept(
               new ClassVisitor(589824) {
                  void note(String var1x) {
                     if (var1x != null && var1x.indexOf(46) >= 0) {
                        var1.add(var1x);
                     }
                  }

                  void noteHandle(Handle var1x) {
                     if (var1x != null) {
                        this.note(var1x.getName());
                     }
                  }

                  void noteValue(Object var1x) {
                     if (var1x instanceof Type var2) {
                        this.note(var2.getInternalName());
                        this.note(var2.getDescriptor());
                     } else if (var1x instanceof Handle var3) {
                        this.noteHandle(var3);
                     }
                  }

                  AnnotationVisitor annotation(AnnotationVisitor var1x) {
                     if (var1x == null) {
                        var1x = new AnnotationVisitor(589824) {};
                     }

                     return new AnnotationVisitor(589824, var1x) {
                        @Override
                        public void visit(String var1x, Object var2) {
                           note(var1x);
                           noteValue(var2);
                           super.visit(var1x, var2);
                        }

                        @Override
                        public void visitEnum(String var1x, String var2, String var3) {
                           note(var1x);
                           note(var2);
                           note(var3);
                           super.visitEnum(var1x, var2, var3);
                        }

                        @Override
                        public AnnotationVisitor visitAnnotation(String var1x, String var2) {
                           note(var1x);
                           note(var2);
                           return annotation(super.visitAnnotation(var1x, var2));
                        }

                        @Override
                        public AnnotationVisitor visitArray(String var1x) {
                           note(var1x);
                           return annotation(super.visitArray(var1x));
                        }
                     };
                  }

                  @Override
                  public AnnotationVisitor visitAnnotation(String var1x, boolean var2) {
                     this.note(var1x);
                     return this.annotation(super.visitAnnotation(var1x, var2));
                  }

                  @Override
                  public AnnotationVisitor visitTypeAnnotation(int var1x, TypePath var2, String var3, boolean var4) {
                     this.note(var3);
                     return this.annotation(super.visitTypeAnnotation(var1x, var2, var3, var4));
                  }

                  @Override
                  public void visitOuterClass(String var1x, String var2, String var3) {
                     this.note(var2);
                  }

                  @Override
                  public FieldVisitor visitField(int var1x, String var2, String var3, String var4, Object var5) {
                     this.note(var2);
                     return new FieldVisitor(589824, super.visitField(var1x, var2, var3, var4, var5)) {
                        @Override
                        public AnnotationVisitor visitAnnotation(String var1x, boolean var2x) {
                           note(var1x);
                           return annotation(super.visitAnnotation(var1x, var2x));
                        }

                        @Override
                        public AnnotationVisitor visitTypeAnnotation(int var1x, TypePath var2x, String var3x, boolean var4x) {
                           note(var3x);
                           return annotation(super.visitTypeAnnotation(var1x, var2x, var3x, var4x));
                        }
                     };
                  }

                  @Override
                  public RecordComponentVisitor visitRecordComponent(String var1x, String var2, String var3) {
                     this.note(var1x);
                     RecordComponentVisitor var4 = super.visitRecordComponent(var1x, var2, var3);
                     if (var4 == null) {
                        var4 = new RecordComponentVisitor(589824) {};
                     }

                     return new RecordComponentVisitor(589824, var4) {
                        @Override
                        public AnnotationVisitor visitAnnotation(String var1x, boolean var2x) {
                           note(var1x);
                           return annotation(super.visitAnnotation(var1x, var2x));
                        }

                        @Override
                        public AnnotationVisitor visitTypeAnnotation(int var1x, TypePath var2x, String var3x, boolean var4x) {
                           note(var3x);
                           return annotation(super.visitTypeAnnotation(var1x, var2x, var3x, var4x));
                        }
                     };
                  }

                  @Override
                  public MethodVisitor visitMethod(int var1x, String var2, String var3, String var4, String[] var5) {
                     this.note(var2);
                     return new MethodVisitor(589824) {
                        @Override
                        public void visitFieldInsn(int var1x, String var2x, String var3x, String var4x) {
                           note(var3x);
                        }

                        @Override
                        public void visitMethodInsn(int var1x, String var2x, String var3x, String var4x, boolean var5x) {
                           note(var3x);
                        }

                        @Override
                        public void visitInvokeDynamicInsn(String var1x, String var2x, Handle var3x, Object... var4x) {
                           note(var1x);
                           noteHandle(var3x);

                           for (Object var8 : var4x) {
                              if (var8 instanceof Handle var9) {
                                 noteHandle(var9);
                              }
                           }
                        }

                        @Override
                        public void visitLdcInsn(Object var1x) {
                           if (var1x instanceof Handle var2x) {
                              noteHandle(var2x);
                           }
                        }

                        @Override
                        public void visitLocalVariable(String var1x, String var2x, String var3x, Label var4x, Label var5x, int var6) {
                           note(var1x);
                        }

                        @Override
                        public void visitParameter(String var1x, int var2x) {
                           note(var1x);
                        }

                        @Override
                        public AnnotationVisitor visitAnnotation(String var1x, boolean var2x) {
                           note(var1x);
                           return annotation(super.visitAnnotation(var1x, var2x));
                        }

                        @Override
                        public AnnotationVisitor visitTypeAnnotation(int var1x, TypePath var2x, String var3x, boolean var4x) {
                           note(var3x);
                           return annotation(super.visitTypeAnnotation(var1x, var2x, var3x, var4x));
                        }

                        @Override
                        public AnnotationVisitor visitParameterAnnotation(int var1x, String var2x, boolean var3x) {
                           note(var2x);
                           return annotation(super.visitParameterAnnotation(var1x, var2x, var3x));
                        }

                        @Override
                        public AnnotationVisitor visitAnnotationDefault() {
                           return annotation(super.visitAnnotationDefault());
                        }

                        @Override
                        public AnnotationVisitor visitInsnAnnotation(int var1x, TypePath var2x, String var3x, boolean var4x) {
                           note(var3x);
                           return annotation(super.visitInsnAnnotation(var1x, var2x, var3x, var4x));
                        }

                        @Override
                        public AnnotationVisitor visitTryCatchAnnotation(int var1x, TypePath var2x, String var3x, boolean var4x) {
                           note(var3x);
                           return annotation(super.visitTryCatchAnnotation(var1x, var2x, var3x, var4x));
                        }

                        @Override
                        public AnnotationVisitor visitLocalVariableAnnotation(
                           int var1x, TypePath var2x, Label[] var3x, Label[] var4x, int[] var5x, String var6, boolean var7
                        ) {
                           note(var6);
                           return annotation(super.visitLocalVariableAnnotation(var1x, var2x, var3x, var4x, var5x, var6, var7));
                        }
                     };
                  }
               },
               0
            );
         return var1.isEmpty() ? Set.of() : Set.copyOf(var1);
      }
   }

   static final class HeaderVerifier extends SimpleVerifier {
      final Hierarchy h;

      HeaderVerifier(ClassNode var1, Hierarchy var2) {
         super(
            589824,
            Type.getObjectType(var1.name),
            var1.superName == null ? null : Type.getObjectType(var1.superName),
            var1.interfaces.stream().map(Type::getObjectType).toList(),
            (var1.access & 512) != 0
         );
         this.h = var2;
      }

      @Override
      protected boolean isInterface(Type var1) {
         return this.h.isInterface(var1.getInternalName());
      }

      @Override
      protected Type getSuperClass(Type var1) {
         String var2 = this.h.parent(var1.getInternalName());
         return var2 == null ? null : Type.getObjectType(var2);
      }

      @Override
      protected boolean isAssignableFrom(Type var1, Type var2) {
         return this.h.assign(var1.getInternalName(), var2.getInternalName());
      }

      @Override
      protected Class<?> getClass(Type var1) {
         throw new IllegalArgumentException("refusing reflective verifier fallback: " + var1);
      }
   }

   private static final class SanitizePreExistingDotted extends ClassVisitor {
      final Set<String> allowed;

      SanitizePreExistingDotted(ClassVisitor var1, Set<String> var2) {
         super(589824, var1);
         this.allowed = var2;
      }

      String fix(String var1) {
         return var1 != null && this.allowed.contains(var1) ? var1.replace('.', '$') : var1;
      }

      Handle fixHandle(Handle var1) {
         if (var1 == null) {
            return null;
         } else {
            String var2 = this.fix(var1.getName());
            return var2 == var1.getName() ? var1 : new Handle(var1.getTag(), var1.getOwner(), var2, var1.getDesc(), var1.isInterface());
         }
      }

      @Override
      public FieldVisitor visitField(int var1, String var2, String var3, String var4, Object var5) {
         return super.visitField(var1, this.fix(var2), var3, var4, var5);
      }

      @Override
      public MethodVisitor visitMethod(int var1, String var2, String var3, String var4, String[] var5) {
         MethodVisitor var6 = super.visitMethod(var1, this.fix(var2), var3, var4, var5);
         return var6 == null ? null : new MethodVisitor(589824, var6) {
            @Override
            public void visitFieldInsn(int var1, String var2x, String var3x, String var4x) {
               super.visitFieldInsn(var1, var2x, SanitizePreExistingDotted.this.fix(var3x), var4x);
            }

            @Override
            public void visitMethodInsn(int var1, String var2x, String var3x, String var4x, boolean var5x) {
               super.visitMethodInsn(var1, var2x, SanitizePreExistingDotted.this.fix(var3x), var4x, var5x);
            }

            @Override
            public void visitInvokeDynamicInsn(String var1, String var2x, Handle var3x, Object... var4x) {
               Object[] var5x = (Object[])var4x.clone();

               for (int var7 = 0; var7 < var5x.length; var7++) {
                  if (var5x[var7] instanceof Handle var6x) {
                     var5x[var7] = SanitizePreExistingDotted.this.fixHandle(var6x);
                  }
               }

               super.visitInvokeDynamicInsn(SanitizePreExistingDotted.this.fix(var1), var2x, SanitizePreExistingDotted.this.fixHandle(var3x), var5x);
            }

            @Override
            public void visitLdcInsn(Object var1) {
               super.visitLdcInsn(var1 instanceof Handle var2x ? SanitizePreExistingDotted.this.fixHandle(var2x) : var1);
            }

            @Override
            public void visitLocalVariable(String var1, String var2x, String var3x, Label var4x, Label var5x, int var6x) {
               super.visitLocalVariable(SanitizePreExistingDotted.this.fix(var1), var2x, var3x, var4x, var5x, var6x);
            }

            @Override
            public void visitParameter(String var1, int var2x) {
               super.visitParameter(SanitizePreExistingDotted.this.fix(var1), var2x);
            }
         };
      }
   }
}
