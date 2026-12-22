package io.combatturbo.agent;

import java.util.Arrays;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.NoSuchElementException;

public final class FastGridState {
   private final Thread owner = Thread.currentThread();
   private final int width;
   private final int height;
   private int[] head;
   private int[] tail;
   private int[] colCount;
   private int[] next;
   private Object[] obj;
   private int occSize = 1;
   private int freeHead;
   private static volatile Thread phaseOwner;
   private static final ThreadLocal<FastGridState.Scratch> QUERY = ThreadLocal.withInitial(FastGridState.Scratch::new);
   private final FastGridState.Scratch ownerScratch = new FastGridState.Scratch();
   public static final Object[][] EMPTY_RECT = new Object[0][];
   private static final Iterator<Object> EMPTY_ITERATOR = new Iterator<Object>() {
      @Override
      public boolean hasNext() {
         return false;
      }

      @Override
      public Object next() {
         throw new NoSuchElementException();
      }
   };

   public static synchronized void publishReadOnlyAiPhase() {
      if (phaseOwner != null) {
         throw new IllegalStateException("AI grid phase already active");
      } else {
         phaseOwner = Thread.currentThread();
      }
   }

   public static synchronized void endReadOnlyAiPhase() {
      if (phaseOwner != null && phaseOwner != Thread.currentThread()) {
         throw new IllegalStateException("AI grid phase owned by another thread");
      } else {
         phaseOwner = null;
      }
   }

   public static boolean readOnlyAiPhase() {
      return phaseOwner != null;
   }

   private void requireMutable() {
      if (readOnlyAiPhase()) {
         throw new IllegalStateException("AI grid mutated during read-only phase");
      }
   }

   public FastGridState(int var1, int var2) {
      if (var1 >= 0 && var2 >= 0) {
         if ((long)var1 * var2 > 2147483647L) {
            throw new OutOfMemoryError("cell count");
         } else {
            this.width = var1;
            this.height = var2;
         }
      } else {
         throw new NegativeArraySizeException();
      }
   }

   public int width() {
      return this.width;
   }

   public int height() {
      return this.height;
   }

   public Object[][] copyRectCells(int var1, int var2, int var3, int var4) {
      if (!readOnlyAiPhase()) {
         return null;
      } else if (var1 >= 0 && var2 >= 0 && var3 >= 0 && var4 >= 0 && (long)var1 + var3 <= this.width && (long)var2 + var4 <= this.height) {
         if (var3 != 0 && var4 != 0 && this.head != null) {
            Object[][] var5 = null;

            for (int var6 = 0; var6 < var3; var6++) {
               int var7 = var1 + var6;
               if (this.colCount[var7] != 0) {
                  int var8 = var7 * this.height + var2;

                  for (int var9 = 0; var9 < var4; var9++) {
                     int var10 = this.head[var8 + var9];
                     if (var10 != 0) {
                        if (var5 == null) {
                           var5 = new Object[var3 * var4][];
                        }

                        int var11 = 0;

                        for (int var12 = var10; var12 != 0; var12 = this.next[var12]) {
                           var11++;
                        }

                        Object[] var15 = new Object[var11];
                        int var13 = 0;

                        for (int var14 = var10; var14 != 0; var14 = this.next[var14]) {
                           var15[var13++] = this.obj[var14];
                        }

                        var5[var6 * var4 + var9] = var15;
                     }
                  }
               }
            }

            return var5 == null ? EMPTY_RECT : var5;
         } else {
            return EMPTY_RECT;
         }
      } else {
         return null;
      }
   }

   private void initCells() {
      int[] var1 = new int[this.width * this.height];
      int[] var2 = new int[var1.length];
      int[] var3 = new int[this.width];
      int[] var4 = new int[64];
      Object[] var5 = new Object[64];
      this.head = var1;
      this.tail = var2;
      this.colCount = var3;
      this.next = var4;
      this.obj = var5;
   }

   private boolean outside(int var1, int var2) {
      return var1 < 0 || var2 < 0 || var1 >= this.width || var2 >= this.height;
   }

   private static int grow(int var0) {
      if (var0 >= 1073741823) {
         throw new OutOfMemoryError("grid capacity");
      } else {
         return var0 * 2;
      }
   }

   public void addCell(int var1, int var2, Object var3) {
      this.requireMutable();
      if (!this.outside(var1, var2)) {
         if (this.head == null) {
            this.initCells();
         }

         int var4 = var1 * this.height + var2;
         int var5 = this.freeHead;
         if (var5 != 0) {
            this.freeHead = this.next[var5];
         } else {
            if (this.occSize == this.next.length) {
               int var6 = grow(this.occSize);
               this.next = Arrays.copyOf(this.next, var6);
               this.obj = Arrays.copyOf(this.obj, var6);
            }

            var5 = this.occSize++;
         }

         this.obj[var5] = var3;
         this.next[var5] = 0;
         if (this.tail[var4] == 0) {
            this.head[var4] = var5;
         } else {
            this.next[this.tail[var4]] = var5;
         }

         this.tail[var4] = var5;
         this.colCount[var1]++;
      }
   }

   public void removeCell(int var1, int var2, Object var3) {
      this.requireMutable();
      if (this.head != null && !this.outside(var1, var2)) {
         int var4 = var1 * this.height + var2;
         int var5 = 0;

         for (int var6 = this.head[var4]; var6 != 0; var6 = this.next[var6]) {
            if (this.obj[var6] == var3 || var3 != null && var3.equals(this.obj[var6])) {
               if (var5 == 0) {
                  this.head[var4] = this.next[var6];
               } else {
                  this.next[var5] = this.next[var6];
               }

               if (this.tail[var4] == var6) {
                  this.tail[var4] = var5;
               }

               this.obj[var6] = null;
               this.next[var6] = this.freeHead;
               this.freeHead = var6;
               this.colCount[var1]--;
               return;
            }

            var5 = var6;
         }
      }
   }

   private static boolean equal(Object var0, Object var1) {
      return var0 == var1 || var0 != null && var0.equals(var1);
   }

   public Iterator<Object> query(int var1, int var2, int var3, int var4) {
      boolean var5 = readOnlyAiPhase();
      if (this.head == null) {
         return EMPTY_ITERATOR;
      } else {
         var1 = Math.max(0, var1);
         var2 = Math.min(this.width - 1, var2);
         var3 = Math.max(0, var3);
         var4 = Math.min(this.height - 1, var4);
         if (var1 <= var2 && var3 <= var4) {
            if (var1 == var2 && var3 == var4) {
               int var6 = this.head[var1 * this.height + var3];
               if (var6 == 0) {
                  return EMPTY_ITERATOR;
               }

               if (this.next[var6] == 0) {
                  return new FastGridState.SingleIterator(this.obj[var6]);
               }
            }

            FastGridState.Scratch var15 = !var5 && Thread.currentThread() == this.owner ? this.ownerScratch : QUERY.get();
            if (var15.busy) {
               return this.scan(var1, var2, var3, var4, null);
            } else {
               var15.busy = true;

               Iterator var7;
               try {
                  var7 = this.scan(var1, var2, var3, var4, var15);
               } finally {
                  var15.busy = false;
               }

               return var7;
            }
         } else {
            return EMPTY_ITERATOR;
         }
      }
   }

   // $VF: Could not verify finally blocks. A semaphore variable has been added to preserve control flow.
   // Please report this to the Vineflower issue tracker, at https://github.com/Vineflower/vineflower/issues with a copy of the class file (if you have the rights to distribute it!)
   private Iterator<Object> scan(int var1, int var2, int var3, int var4, FastGridState.Scratch var5) {
      boolean var6 = var5 != null;
      Object var7 = null;
      Object var8 = null;
      Object var9 = null;
      Object var10 = null;
      int var11 = 0;
      LinkedHashSet var12 = null;
      boolean var21 = false /* VF: Semaphore variable */;

      Object var23;
      try {
         var21 = true;

         for (int var13 = var1; var13 <= var2; var13++) {
            if (this.colCount[var13] != 0) {
               int var14 = var13 * this.height;

               for (int var15 = var3; var15 <= var4; var15++) {
                  for (int var16 = this.head[var14 + var15]; var16 != 0; var16 = this.next[var16]) {
                     Object var17 = this.obj[var16];
                     if (var11 == 5) {
                        if (var6) {
                           var5.addHashed(var17);
                        } else {
                           var12.add(var17);
                        }
                     } else if ((var11 <= 0 || !equal(var17, var7))
                        && (var11 <= 1 || !equal(var17, var8))
                        && (var11 <= 2 || !equal(var17, var9))
                        && (var11 <= 3 || !equal(var17, var10))) {
                        switch (var11++) {
                           case 0:
                              var7 = var17;
                              break;
                           case 1:
                              var8 = var17;
                              break;
                           case 2:
                              var9 = var17;
                              break;
                           case 3:
                              var10 = var17;
                              break;
                           case 4:
                              if (var6) {
                                 var5.beginSpill();
                                 var5.addHashed(var7);
                                 var5.addHashed(var8);
                                 var5.addHashed(var9);
                                 var5.addHashed(var10);
                                 var5.addHashed(var17);
                              } else {
                                 var12 = new LinkedHashSet();
                                 var12.add(var7);
                                 var12.add(var8);
                                 var12.add(var9);
                                 var12.add(var10);
                                 var12.add(var17);
                              }
                        }
                     }
                  }
               }
            }
         }
         var23 = switch (var11) {
            case 0 -> EMPTY_ITERATOR;
            case 1 -> new FastGridState.SingleIterator(var7);
            case 2 -> new FastGridState.PairIterator(var7, var8);
            case 3 -> new FastGridState.TripleIterator(var7, var8, var9);
            case 4 -> new FastGridState.QuadIterator(var7, var8, var9, var10);
            default -> new FastGridState.ArrayIterator(var6 ? Arrays.copyOf(var5.scratchOut, var5.used) : var12.toArray());
         };
         var21 = false;
      } finally {
         if (var21) {
            if (var11 == 5 && var6) {
               for (int var19 = 0; var19 < var5.used; var19++) {
                  var5.keys[var5.touched[var19]] = null;
                  var5.scratchOut[var19] = null;
               }

               var5.used = 0;
            }
         }
      }

      if (var11 == 5 && var6) {
         for (int var24 = 0; var24 < var5.used; var24++) {
            var5.keys[var5.touched[var24]] = null;
            var5.scratchOut[var24] = null;
         }

         var5.used = 0;
      }

      return (Iterator<Object>)var23;
   }

   private static final class ArrayIterator implements Iterator<Object> {
      private final Object[] values;
      private int pos;

      ArrayIterator(Object[] var1) {
         this.values = var1;
      }

      @Override
      public boolean hasNext() {
         return this.pos < this.values.length;
      }

      @Override
      public Object next() {
         if (!this.hasNext()) {
            throw new NoSuchElementException();
         } else {
            return this.values[this.pos++];
         }
      }
   }

   private static final class PairIterator implements Iterator<Object> {
      private Object v0;
      private Object v1;
      private int pos;

      PairIterator(Object var1, Object var2) {
         this.v0 = var1;
         this.v1 = var2;
      }

      @Override
      public boolean hasNext() {
         return this.pos < 2;
      }

      @Override
      public Object next() {
         Object var1;
         switch (this.pos) {
            case 0:
               var1 = this.v0;
               this.v0 = null;
               break;
            case 1:
               var1 = this.v1;
               this.v1 = null;
               break;
            default:
               throw new NoSuchElementException();
         }

         this.pos++;
         return var1;
      }
   }

   private static final class QuadIterator implements Iterator<Object> {
      private Object v0;
      private Object v1;
      private Object v2;
      private Object v3;
      private int pos;

      QuadIterator(Object var1, Object var2, Object var3, Object var4) {
         this.v0 = var1;
         this.v1 = var2;
         this.v2 = var3;
         this.v3 = var4;
      }

      @Override
      public boolean hasNext() {
         return this.pos < 4;
      }

      @Override
      public Object next() {
         Object var1;
         switch (this.pos) {
            case 0:
               var1 = this.v0;
               this.v0 = null;
               break;
            case 1:
               var1 = this.v1;
               this.v1 = null;
               break;
            case 2:
               var1 = this.v2;
               this.v2 = null;
               break;
            case 3:
               var1 = this.v3;
               this.v3 = null;
               break;
            default:
               throw new NoSuchElementException();
         }

         this.pos++;
         return var1;
      }
   }

   private static final class Scratch {
      Object[] keys;
      Object[] scratchOut;
      int[] stamp;
      int[] hash;
      int[] touched;
      int epoch;
      int mask;
      int used;
      boolean busy;

      private void table(int var1) {
         this.keys = new Object[var1];
         this.stamp = new int[var1];
         this.hash = new int[var1];
         this.mask = var1 - 1;
      }

      private void insert(Object var1, int var2) {
         int var3;
         for (var3 = var2 & this.mask; this.stamp[var3] == this.epoch; var3 = var3 + 1 & this.mask) {
            Object var4 = this.keys[var3];
            if (this.hash[var3] == var2 && (var4 == var1 || var1 != null && var1.equals(var4))) {
               return;
            }
         }

         this.stamp[var3] = this.epoch;
         this.hash[var3] = var2;
         this.keys[var3] = var1;
         this.touched[this.used] = var3;
         this.scratchOut[this.used++] = var1;
         if (this.used == this.keys.length / 2) {
            int[] var8 = this.hash;
            this.table(FastGridState.grow(this.keys.length));

            for (int var5 = 0; var5 < this.used; var5++) {
               int var6 = var8[this.touched[var5]];
               int var7 = var6 & this.mask;

               while (this.stamp[var7] == this.epoch) {
                  var7 = var7 + 1 & this.mask;
               }

               this.hash[var7] = var6;
               this.stamp[var7] = this.epoch;
               this.keys[var7] = this.scratchOut[var5];
               this.touched[var5] = var7;
            }

            this.scratchOut = Arrays.copyOf(this.scratchOut, this.keys.length / 2);
            this.touched = Arrays.copyOf(this.touched, this.keys.length / 2);
         }
      }

      private void beginSpill() {
         if (this.keys == null) {
            this.table(16);
            this.scratchOut = new Object[8];
            this.touched = new int[8];
         }

         if (++this.epoch <= 0) {
            Arrays.fill(this.stamp, 0);
            this.epoch = 1;
         }
      }

      private void addHashed(Object var1) {
         int var2 = var1 == null ? 0 : var1.hashCode();
         this.insert(var1, var2 ^ var2 >>> 16);
      }
   }

   private static final class SingleIterator implements Iterator<Object> {
      private Object item;
      private boolean ready = true;

      SingleIterator(Object var1) {
         this.item = var1;
      }

      @Override
      public boolean hasNext() {
         return this.ready;
      }

      @Override
      public Object next() {
         if (!this.ready) {
            throw new NoSuchElementException();
         } else {
            this.ready = false;
            Object var1 = this.item;
            this.item = null;
            return var1;
         }
      }
   }

   private static final class TripleIterator implements Iterator<Object> {
      private Object v0;
      private Object v1;
      private Object v2;
      private int pos;

      TripleIterator(Object var1, Object var2, Object var3) {
         this.v0 = var1;
         this.v1 = var2;
         this.v2 = var3;
      }

      @Override
      public boolean hasNext() {
         return this.pos < 3;
      }

      @Override
      public Object next() {
         Object var1;
         switch (this.pos) {
            case 0:
               var1 = this.v0;
               this.v0 = null;
               break;
            case 1:
               var1 = this.v1;
               this.v1 = null;
               break;
            case 2:
               var1 = this.v2;
               this.v2 = null;
               break;
            default:
               throw new NoSuchElementException();
         }

         this.pos++;
         return var1;
      }
   }
}
