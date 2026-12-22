package io.combatturbo.agent.render;

import java.lang.StackWalker.Option;
import java.lang.StackWalker.StackFrame;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.net.URL;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.IntBuffer;
import java.security.CodeSource;
import java.util.Iterator;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;

final class GlBridge implements RenderBatch.Driver {
   private static final Class<?> I = int.class;
   private static final Class<?> V = void.class;
   private static final Class<?> L = long.class;
   private static final Class<?> F = float.class;
   private static final Class<?> B = byte.class;
   static final int ARRAY = 34962;
   static final int TEX = 3553;
   static final int BLEND = 3042;
   static final int T0 = 33984;
   static final int VBO_CAPACITY = 4194300;
   private final GlBridge.Classes classes;
   private final BooleanSupplier world;
   private GlBridge.API a;
   private boolean noAPI;
   final IntBuffer ints = ByteBuffer.allocateDirect(64).order(ByteOrder.nativeOrder()).asIntBuffer();
   private final WeakHashMap<Object, GlBridge.Caps> cache = new WeakHashMap<>();
   private GlBridge.Caps c;

   private static Class<?> api(String var0) throws ClassNotFoundException {
      return Class.forName("org.lwjgl.opengl." + var0, false, GlBridge.class.getClassLoader());
   }

   GlBridge() {
      this(GlBridge::api, GlBridge.WorldStack::vanilla);
   }

   GlBridge(GlBridge.Classes var1, BooleanSupplier var2) {
      this.classes = var1;
      this.world = var2;
   }

   private MethodHandle fn(String var1, String var2, Class<?> var3, Class<?>... var4) throws ReflectiveOperationException {
      return MethodHandles.publicLookup().findStatic(this.classes.get(var1), var2, MethodType.methodType(var3, var4));
   }

   void verifyBindings() throws ReflectiveOperationException {
      if (this.a == null) {
         this.a = new GlBridge.API();
      }
   }

   @Override
   public Object context() throws Throwable {
      if (this.noAPI) {
         return null;
      } else {
         if (this.a == null) {
            try {
               this.a = new GlBridge.API();
            } catch (LinkageError | ReflectiveOperationException var3) {
               this.noAPI = true;
               RenderBatch.reason("LWJGL 2 binding unavailable: " + var3.getClass().getSimpleName());
               return null;
            }
         }

         if (!(boolean)this.a.created.invokeExact()) {
            return null;
         } else {
            try {
               return (Object)this.a.current.invokeExact();
            } catch (IllegalStateException var2) {
               return null;
            }
         }
      }
   }

   private boolean has(Object var1, String var2) throws ReflectiveOperationException {
      return var1.getClass().getField(var2).getBoolean(var1);
   }

   private int q(int var1) throws Throwable {
      return (int)this.a.get.invokeExact((int)var1);
   }

   private boolean on(int var1) throws Throwable {
      return (boolean)this.a.on.invokeExact((int)var1);
   }

   private void wrap(int var1) throws Throwable {
      this.a.wrap.invokeExact((int)3553, (int)10242, (int)var1);
      this.a.wrap.invokeExact((int)3553, (int)10243, (int)var1);
   }

   private GlBridge.Caps probe(Object var1) throws Throwable {
      GlBridge.Caps var2 = new GlBridge.Caps();
      if (this.has(var1, "OpenGL15") && this.has(var1, "OpenGL11")) {
         boolean var3 = this.has(var1, "OpenGL30");
         boolean var4 = this.has(var1, "OpenGL31");
         boolean var5 = this.has(var1, "OpenGL32");
         if ((!var5 || (this.q(37158) & 2) != 0) && (var5 || !var4 || this.has(var1, "GL_ARB_compatibility")) && (!var3 || (this.q(33310) & 1) == 0)) {
            var2.vao = var3;
            var2.arbVao = !var3 && this.has(var1, "GL_ARB_vertex_array_object");
            var2.gl20 = this.has(var1, "OpenGL20");
            var2.arbShaders = !var2.gl20 && this.has(var1, "GL_ARB_shader_objects");
            var2.separateFbo = var3 || this.has(var1, "GL_ARB_framebuffer_object");
            var2.fbo = var2.separateFbo || this.has(var1, "GL_EXT_framebuffer_object");
            var2.pipe = this.has(var1, "OpenGL41") || this.has(var1, "GL_ARB_separate_shader_objects");
            var2.vertexProg = this.has(var1, "GL_ARB_vertex_program");
            var2.fragmentProg = this.has(var1, "GL_ARB_fragment_program");
            var2.rect = this.has(var1, "GL_ARB_texture_rectangle") || this.has(var1, "GL_EXT_texture_rectangle");
            var2.units = Math.max(1, this.q(34018));
            var2.attribs = var2.gl20 ? this.q(34921) : 0;
            var2.maxModelView = this.q(3382);
            if (!var2.vao && !var2.arbVao) {
               var2.maxClientAttrib = this.q(3387);
            }

            if (!var2.vao && !var2.arbVao && !var2.gl20 && var2.vertexProg) {
               var2.denied = "legacy generic array state is opaque";
            }

            return var2;
         } else {
            var2.denied = "not a compatibility context";
            return var2;
         }
      } else {
         var2.denied = "no GL15 compatibility functions";
         return var2;
      }
   }

   @Override
   public boolean worldPass() {
      return this.world.getAsBoolean();
   }

   @Override
   public String admit(Object var1) throws Throwable {
      this.c = this.cache.get(var1);
      if (this.c == null) {
         this.c = this.probe(var1);
         this.cache.put(var1, this.c);
      }

      if (this.c.denied != null) {
         return this.c.denied;
      } else if (this.q(2976) != 5888 || this.q(3136) != 7168 || this.q(2867) != 0) {
         return "matrix/render/list mode";
      } else if (this.q(2979) >= this.c.maxModelView) {
         return "modelview stack exhausted";
      } else if (this.q(34016) != 33984 || this.q(34017) != 33984) {
         return "non-default active texture";
      } else if ((!this.c.gl20 || this.q(35725) == 0)
         && (!this.c.arbShaders || (int)this.a.arbProgram.invokeExact((int)35648) == 0)
         && (!this.c.pipe || this.q(33370) == 0)) {
         if (!this.c.fbo || this.q(36006) == 0 && (!this.c.separateFbo || this.q(36010) == 0)) {
            if ((!this.c.vertexProg || !this.on(34336)) && (!this.c.fragmentProg || !this.on(34820))) {
               if (this.on(2896) || this.on(2903) || this.on(3168) || this.on(3169) || this.on(3170) || this.on(3171)) {
                  return "lighting, color material or generated coordinates";
               } else if (!this.on(3552) && !this.on(32879) && !this.on(34067) && (!this.c.rect || !this.on(34037))) {
                  this.a.gets.invokeExact((int)2880, (IntBuffer)this.ints);
                  if (this.ints.get(0) == 6914 && this.ints.get(1) == 6914 && this.q(2900) == 7425) {
                     boolean var2 = !this.c.vao && !this.c.arbVao;
                     if (var2) {
                        if (this.q(2993) >= this.c.maxClientAttrib) {
                           return "client stack exhausted";
                        }

                        if (this.on(32885) || this.on(32887) || this.on(32889) || this.on(33879) || this.on(33886)) {
                           return "foreign legacy client array";
                        }

                        for (int var3 = 0; var3 < this.c.attribs; var3++) {
                           this.a.attrib.invokeExact((int)var3, (int)34338, (IntBuffer)this.ints);
                           if (this.ints.get(0) != 0) {
                              return "foreign generic attribute";
                           }
                        }
                     }

                     try {
                        for (int var13 = 1; var13 < this.c.units; var13++) {
                           this.a.serverUnit.invokeExact((int)(33984 + var13));
                           if (this.on(3553) || this.on(3552) || this.on(32879) || this.on(34067) || this.c.rect && this.on(34037)) {
                              return "multitexture pass";
                           }

                           if (var2) {
                              this.a.clientUnit.invokeExact((int)(33984 + var13));
                              if (this.on(32888)) {
                                 return "foreign multitexture client array";
                              }
                           }
                        }
                     } finally {
                        this.a.serverUnit.invokeExact((int)33984);
                        if (var2) {
                           this.a.clientUnit.invokeExact((int)33984);
                        }
                     }

                     this.c.priorArray = this.q(34964);
                     this.c.priorVao = var2 ? 0 : this.q(34229);
                     if (this.c.vbo == 0) {
                        this.c.vbo = (int)this.a.gen.invokeExact();
                     }

                     if (!var2 && this.c.privateVao == 0) {
                        this.c.privateVao = (int)(this.c.vao ? this.a.genVao : this.a.genArbVao).invokeExact();
                     }

                     if (this.c.vbo == 0 || !var2 && this.c.privateVao == 0) {
                        return "cannot allocate streaming object";
                     } else {
                        if (!this.c.streamingReady) {
                           MethodHandle var14 = this.c.vao ? this.a.bindVao : this.a.bindArbVao;

                           try {
                              this.a.bind.invokeExact((int)34962, (int)this.c.vbo);
                              this.a.data.invokeExact((int)34962, (long)4194300L, (int)35040);
                              if (!var2) {
                                 var14.invokeExact((int)this.c.privateVao);
                                 this.setupArrays();
                              }

                              this.c.streamingReady = true;
                           } finally {
                              if (!var2) {
                                 var14.invokeExact((int)this.c.priorVao);
                              }

                              this.a.bind.invokeExact((int)34962, (int)this.c.priorArray);
                           }
                        }

                        return null;
                     }
                  } else {
                     return "non-smooth or non-fill";
                  }
               } else {
                  return "non-2D texture";
               }
            } else {
               return "assembly program";
            }
         } else {
            return "offscreen framebuffer";
         }
      } else {
         return "shader or program pipeline";
      }
   }

   private void setupArrays() throws Throwable {
      this.a.vertex.invokeExact((int)2, (int)5126, (int)20, (long)0L);
      this.a.coord.invokeExact((int)2, (int)5126, (int)20, (long)8L);
      this.a.col.invokeExact((int)4, (int)5121, (int)20, (long)16L);
      this.a.enableArr.invokeExact((int)32884);
      this.a.enableArr.invokeExact((int)32888);
      this.a.enableArr.invokeExact((int)32886);
   }

   @Override
   public void draw(RenderBatch.State var1, ByteBuffer var2) throws Throwable {
      int var3 = var2.remaining();
      if (var3 != 0) {
         if (var3 <= 4194300 && var3 % 80 == 0) {
            int var4 = var3 / 20;
            boolean var5 = var1.kind == 1;
            boolean var6 = this.c.vao || this.c.arbVao;
            MethodHandle var7 = this.c.vao ? this.a.bindVao : this.a.bindArbVao;
            if (var5) {
               this.a.bindTex.invokeExact((int)3553, (int)var1.texture);
               if (var1.clamp) {
                  this.wrap(33071);
               }

               this.a.enable.invokeExact((int)3553);
               this.a.enable.invokeExact((int)3042);
            }

            if (var5 || var1.kind == 3) {
               this.a.blend.invokeExact((int)var1.src, (int)var1.dst);
            }

            if (!var6) {
               this.a.push.invokeExact((int)2);
            }

            try {
               this.a.bind.invokeExact((int)34962, (int)this.c.vbo);
               if (var3 > 4194300 - this.c.writeOffset) {
                  this.a.data.invokeExact((int)34962, (long)4194300L, (int)35040);
                  this.c.writeOffset = 0;
                  RenderBatch.noteOrphan();
               }

               int var8 = this.c.writeOffset;
               this.a.sub.invokeExact((int)34962, (long)var8, (ByteBuffer)var2);
               this.c.writeOffset = var8 + var3;
               if (var6) {
                  var7.invokeExact((int)this.c.privateVao);
               } else {
                  this.setupArrays();
               }

               this.a.draw.invokeExact((int)7, (int)(var8 / 20), (int)var4);
            } finally {
               if (var6) {
                  var7.invokeExact((int)this.c.priorVao);
               } else {
                  this.a.pop.invokeExact();
               }

               this.a.bind.invokeExact((int)34962, (int)this.c.priorArray);
               if (var5) {
                  this.a.disable.invokeExact((int)3042);
                  if (var1.clamp) {
                     this.wrap(10497);
                  }
               }

               int var10 = var1.lastColor;
               this.a.color.invokeExact((byte)((byte)(var10 >>> 24)), (byte)((byte)(var10 >>> 16)), (byte)((byte)(var10 >>> 8)), (byte)((byte)var10));
               this.a.uv.invokeExact((float)var1.lastU, (float)var1.lastV);
            }
         } else {
            throw new IllegalArgumentException("invalid quad upload range");
         }
      }
   }

   private final class API {
      final MethodHandle current = GlBridge.this.fn("GLContext", "getCapabilities", GlBridge.this.classes.get("ContextCapabilities"))
         .asType(MethodType.methodType(Object.class));
      final MethodHandle created = GlBridge.this.fn("Display", "isCreated", boolean.class);
      final MethodHandle get = GlBridge.this.fn("GL11", "glGetInteger", GlBridge.I, GlBridge.I);
      final MethodHandle gets = GlBridge.this.fn("GL11", "glGetInteger", GlBridge.V, GlBridge.I, IntBuffer.class);
      final MethodHandle on = GlBridge.this.fn("GL11", "glIsEnabled", boolean.class, GlBridge.I);
      final MethodHandle enable = GlBridge.this.fn("GL11", "glEnable", GlBridge.V, GlBridge.I);
      final MethodHandle disable = GlBridge.this.fn("GL11", "glDisable", GlBridge.V, GlBridge.I);
      final MethodHandle bindTex = GlBridge.this.fn("GL11", "glBindTexture", GlBridge.V, GlBridge.I, GlBridge.I);
      final MethodHandle wrap = GlBridge.this.fn("GL11", "glTexParameteri", GlBridge.V, GlBridge.I, GlBridge.I, GlBridge.I);
      final MethodHandle blend = GlBridge.this.fn("GL11", "glBlendFunc", GlBridge.V, GlBridge.I, GlBridge.I);
      final MethodHandle color = GlBridge.this.fn("GL11", "glColor4ub", GlBridge.V, GlBridge.B, GlBridge.B, GlBridge.B, GlBridge.B);
      final MethodHandle uv = GlBridge.this.fn("GL11", "glTexCoord2f", GlBridge.V, GlBridge.F, GlBridge.F);
      final MethodHandle gen = GlBridge.this.fn("GL15", "glGenBuffers", GlBridge.I);
      final MethodHandle bind = GlBridge.this.fn("GL15", "glBindBuffer", GlBridge.V, GlBridge.I, GlBridge.I);
      final MethodHandle data = GlBridge.this.fn("GL15", "glBufferData", GlBridge.V, GlBridge.I, GlBridge.L, GlBridge.I);
      final MethodHandle sub = GlBridge.this.fn("GL15", "glBufferSubData", GlBridge.V, GlBridge.I, GlBridge.L, ByteBuffer.class);
      final MethodHandle vertex = GlBridge.this.fn("GL11", "glVertexPointer", GlBridge.V, GlBridge.I, GlBridge.I, GlBridge.I, GlBridge.L);
      final MethodHandle coord = GlBridge.this.fn("GL11", "glTexCoordPointer", GlBridge.V, GlBridge.I, GlBridge.I, GlBridge.I, GlBridge.L);
      final MethodHandle col = GlBridge.this.fn("GL11", "glColorPointer", GlBridge.V, GlBridge.I, GlBridge.I, GlBridge.I, GlBridge.L);
      final MethodHandle enableArr = GlBridge.this.fn("GL11", "glEnableClientState", GlBridge.V, GlBridge.I);
      final MethodHandle draw = GlBridge.this.fn("GL11", "glDrawArrays", GlBridge.V, GlBridge.I, GlBridge.I, GlBridge.I);
      final MethodHandle push = GlBridge.this.fn("GL11", "glPushClientAttrib", GlBridge.V, GlBridge.I);
      final MethodHandle pop = GlBridge.this.fn("GL11", "glPopClientAttrib", GlBridge.V);
      final MethodHandle serverUnit = GlBridge.this.fn("GL13", "glActiveTexture", GlBridge.V, GlBridge.I);
      final MethodHandle clientUnit = GlBridge.this.fn("GL13", "glClientActiveTexture", GlBridge.V, GlBridge.I);
      final MethodHandle genVao = GlBridge.this.fn("GL30", "glGenVertexArrays", GlBridge.I);
      final MethodHandle bindVao = GlBridge.this.fn("GL30", "glBindVertexArray", GlBridge.V, GlBridge.I);
      final MethodHandle genArbVao = GlBridge.this.fn("ARBVertexArrayObject", "glGenVertexArrays", GlBridge.I);
      final MethodHandle bindArbVao = GlBridge.this.fn("ARBVertexArrayObject", "glBindVertexArray", GlBridge.V, GlBridge.I);
      final MethodHandle arbProgram = GlBridge.this.fn("ARBShaderObjects", "glGetHandleARB", GlBridge.I, GlBridge.I);
      final MethodHandle attrib = GlBridge.this.fn("GL20", "glGetVertexAttrib", GlBridge.V, GlBridge.I, GlBridge.I, IntBuffer.class);

      API() throws ReflectiveOperationException {
      }
   }

   private static final class Caps {
      boolean vao;
      boolean arbVao;
      boolean fbo;
      boolean separateFbo;
      boolean gl20;
      boolean arbShaders;
      boolean pipe;
      boolean vertexProg;
      boolean fragmentProg;
      boolean rect;
      int vbo;
      int privateVao;
      int units;
      int attribs;
      int priorArray;
      int priorVao;
      int maxModelView;
      int maxClientAttrib;
      int writeOffset;
      boolean streamingReady;
      String denied;
   }

   interface Classes {
      Class<?> get(String var1) throws ClassNotFoundException;
   }

   private static final class WorldStack {
      static final StackWalker WALK = StackWalker.getInstance(Option.RETAIN_CLASS_REFERENCE);
      static final URL GAME = anchor("com.fs.starfarer.combat.CombatEngine");
      static final URL COMMON = anchor("com.fs.graphics.Sprite");
      static final ClassValue<Boolean> TRUST = new ClassValue<Boolean>() {
         protected Boolean computeValue(Class<?> var1) {
            if (var1.getClassLoader() == GlBridge.class.getClassLoader() && var1.getName().startsWith("com.fs.")) {
               CodeSource var2 = var1.getProtectionDomain().getCodeSource();
               if (var2 == null) {
                  return false;
               } else {
                  String var3 = var2.getLocation().toExternalForm();
                  return GlBridge.WorldStack.GAME != null && var3.equals(GlBridge.WorldStack.GAME.toExternalForm())
                     || GlBridge.WorldStack.COMMON != null && var3.equals(GlBridge.WorldStack.COMMON.toExternalForm());
               }
            } else {
               return false;
            }
         }
      };

      static URL anchor(String var0) {
         try {
            return Class.forName(var0, false, GlBridge.class.getClassLoader()).getProtectionDomain().getCodeSource().getLocation();
         } catch (LinkageError | Exception var2) {
            return null;
         }
      }

      static boolean vanilla() {
         return WALK.walk(var0 -> {
            Iterator var1 = var0.iterator();
            boolean var2 = false;

            while (var1.hasNext()) {
               StackFrame var3 = (StackFrame)var1.next();
               Class var4 = var3.getDeclaringClass();
               String var5 = var4.getName();
               if (!var5.startsWith("io.combatturbo.agent.render.") || var4.getClassLoader() != GlBridge.class.getClassLoader()) {
                  if (!TRUST.get(var4)) {
                     return false;
                  }

                  if (var5.equals("com.fs.starfarer.combat.CombatEngine") && var3.getMethodName().equals("render")) {
                     var2 = true;
                  }

                  if (var5.equals("com.fs.starfarer.combat.CombatState") && var3.getMethodName().equals("traverse")) {
                     return var2;
                  }
               }
            }

            return false;
         });
      }
   }
}
