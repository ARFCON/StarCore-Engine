package io.combatturbo.agent.campaign;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

public final class ReachIndexState {
   private static final String C = "com.fs.starfarer.campaign.";
   private static final String MARKET = "com.fs.starfarer.campaign.econ.Market";
   private static final String REACH = "com.fs.starfarer.campaign.econ.reach.ReachEconomy";
   private static final String ENTITY = "com.fs.starfarer.campaign.BaseCampaignEntity";
   private static final String BASE = "com.fs.starfarer.campaign.BaseLocation";
   private static final AtomicLong ECONOMY_INDEX_EPOCH = new AtomicLong();
   private static final ReachIndexState.Unknown UNKNOWN = new ReachIndexState.Unknown();
   private static final ClassValue<ReachIndexState.Reader> READERS = new ClassValue<ReachIndexState.Reader>() {
      protected ReachIndexState.Reader computeValue(Class<?> var1) {
         try {
            if (var1.getName().equals("com.fs.starfarer.campaign.econ.Market")) {
               return new ReachIndexState.Reader(ReachIndexState.field(var1, "primaryEntity"), ReachIndexState.field(var1, "id"), null, null);
            }

            String var2 = var1.getName();
            if (var2.equals("com.fs.starfarer.campaign.StarSystem")
               || var2.equals("com.fs.starfarer.campaign.Hyperspace")
               || var2.equals("com.fs.starfarer.campaign.BaseLocation")) {
               if (var1.getMethod("equals", Object.class).getDeclaringClass() != Object.class || var1.getMethod("hashCode").getDeclaringClass() != Object.class
                  )
                {
                  return new ReachIndexState.Reader(null, null, null, null);
               }

               Class var3 = var1.getMethod("getId").getDeclaringClass();
               if (var3.getName().equals("com.fs.starfarer.campaign.StarSystem")) {
                  return new ReachIndexState.Reader(null, null, null, ReachIndexState.field(var3, "baseName"));
               }

               if (var3.getName().equals("com.fs.starfarer.campaign.BaseLocation")) {
                  return new ReachIndexState.Reader(null, null, null, ReachIndexState.field(var3, "displayName"));
               }
            }

            Class var5 = ReachIndexState.owner(var1, "com.fs.starfarer.campaign.BaseCampaignEntity");
            if (var5.isAssignableFrom(var1)
               && Arrays.stream(var1.getMethods())
                  .filter(var0 -> var0.getName().equals("getContainingLocation") && var0.getParameterCount() == 0)
                  .allMatch(var1x -> var1x.getDeclaringClass() == var5)) {
               return new ReachIndexState.Reader(null, null, ReachIndexState.field(var5, "containingLocation"), null);
            }
         } catch (RuntimeException | LinkageError | ReflectiveOperationException var4) {
         }

         return new ReachIndexState.Reader(null, null, null, null);
      }
   };
   private static final ReachIndexState.Access EXACT = new ReachIndexState.Access() {
      Object get(Object var1, Field var2) throws ReflectiveOperationException {
         if (var2 == null) {
            throw ReachIndexState.UNKNOWN;
         } else {
            return var2.get(var1);
         }
      }

      @Override
      public Object primary(Object var1) throws ReflectiveOperationException {
         return this.get(var1, ReachIndexState.READERS.get(var1.getClass()).primary);
      }

      @Override
      public String marketId(Object var1) throws ReflectiveOperationException {
         return (String)this.get(var1, ReachIndexState.READERS.get(var1.getClass()).id);
      }

      @Override
      public Object location(Object var1) throws ReflectiveOperationException {
         return this.get(var1, ReachIndexState.READERS.get(var1.getClass()).containing);
      }

      @Override
      public String locationName(Object var1) throws ReflectiveOperationException {
         String var2 = (String)this.get(var1, ReachIndexState.READERS.get(var1.getClass()).name);
         if (var2 == null) {
            throw ReachIndexState.UNKNOWN;
         } else {
            return var2;
         }
      }
   };
   private static final ClassValue<Optional<ReachIndexState.Fields>> REACH_FIELDS = new ClassValue<Optional<ReachIndexState.Fields>>() {
      protected Optional<ReachIndexState.Fields> computeValue(Class<?> var1) {
         if (!var1.getName().equals("com.fs.starfarer.campaign.econ.reach.ReachEconomy")) {
            return Optional.empty();
         } else {
            try {
               return Optional.of(
                  new ReachIndexState.Fields(
                     ReachIndexState.field(var1, "markets"),
                     ReachIndexState.field(var1, "locationsWithMarkets"),
                     ReachIndexState.field(var1, "idToMarket"),
                     ReachIndexState.field(var1, "locationToMarket"),
                     ReachIndexState.field(var1, "io$ct$reachExposed"),
                     ReachIndexState.field(var1, "io$ct$reachBucketExposed"),
                     ReachIndexState.field(var1, "io$ct$reachState"),
                     ReachIndexState.field(var1, "locationCacheNeedsUpdate"),
                     ReachIndexState.field(var1, "io$ct$reachEpoch")
                  )
               );
            } catch (RuntimeException | LinkageError | ReflectiveOperationException var3) {
               return Optional.empty();
            }
         }
      }
   };

   private ReachIndexState() {
   }

   public static void mutation() {
      ECONOMY_INDEX_EPOCH.incrementAndGet();
   }

   private static Field field(Class<?> var0, String var1) throws ReflectiveOperationException {
      Field var2 = var0.getDeclaredField(var1);
      if (!var2.trySetAccessible()) {
         throw new IllegalAccessException(var1);
      } else {
         return var2;
      }
   }

   private static Class<?> owner(Class<?> var0, String var1) throws ClassNotFoundException {
      return Class.forName(var1, false, var0.getClassLoader());
   }

   private static boolean eligible(ReachIndexState.Fields var0, Object var1) throws ReflectiveOperationException {
      return !var0.exposed.getBoolean(var1)
         && !var0.bucketExposed.getBoolean(var1)
         && !var0.dirty.getBoolean(var1)
         && var0.locations.get(var1) != null
         && var0.byId.get(var1) != null
         && var0.byLocation.get(var1) != null;
   }

   public static boolean hasValueLookup(Object var0) {
      return var0 != null && REACH_FIELDS.get(var0.getClass()).isPresent();
   }

   public static void idMapExposed() {
      try {
         System.err.println("[combat-turbo] ReachEconomy: live idToMarket exposed; RC8 clears and reuses this map. Cache disabled for this instance.");
      } catch (Throwable var1) {
      }
   }

   public static boolean reuse(Object var0) {
      if (var0 == null) {
         return false;
      } else {
         ReachIndexState.Fields var1 = REACH_FIELDS.get(var0.getClass()).orElse(null);
         if (var1 == null) {
            return false;
         } else {
            ReachIndexState.Snapshot var2 = null;

            try {
               var2 = (ReachIndexState.Snapshot)var1.snapshot.get(var0);
               long var3 = ECONOMY_INDEX_EPOCH.get();
               if (var2 != null
                  && var2.owner == Thread.currentThread()
                  && var2.valid
                  && eligible(var1, var0)
                  && var2.epoch == var3
                  && var2.rebuild == var1.epoch.getLong(var0)
                  && var2.locationSet == var1.locations.get(var0)
                  && var2.idMap == var1.byId.get(var0)
                  && var2.locationMap == var1.byLocation.get(var0)
                  && var2.matches(var1.markets.get(var0), EXACT)
                  && var3 == ECONOMY_INDEX_EPOCH.get()) {
                  return true;
               }
            } catch (RuntimeException | LinkageError | ReflectiveOperationException var5) {
            }

            if (var2 != null) {
               var2.valid = false;
            }

            return false;
         }
      }
   }

   public static void capture(Object var0) {
      if (var0 != null) {
         ReachIndexState.Fields var1 = REACH_FIELDS.get(var0.getClass()).orElse(null);
         if (var1 != null) {
            ReachIndexState.Snapshot var2 = null;

            try {
               var2 = (ReachIndexState.Snapshot)var1.snapshot.get(var0);
               if (var2 != null) {
                  var2.valid = false;
               }

               if (!eligible(var1, var0)) {
                  return;
               }

               if (var2 == null) {
                  var2 = new ReachIndexState.Snapshot();
                  var1.snapshot.set(var0, var2);
               }

               if (var2.owner != Thread.currentThread()) {
                  return;
               }

               long var3 = ECONOMY_INDEX_EPOCH.get();
               long var5 = var1.epoch.getLong(var0);
               var2.fill(var1.markets.get(var0), EXACT, var3, var5, var1.locations.get(var0), var1.byId.get(var0), var1.byLocation.get(var0));
               if (var3 != ECONOMY_INDEX_EPOCH.get() || var5 != var1.epoch.getLong(var0)) {
                  var2.valid = false;
               }
            } catch (RuntimeException | LinkageError | ReflectiveOperationException var7) {
               if (var2 != null) {
                  var2.valid = false;
               }
            }
         }
      }
   }

   interface Access {
      Object primary(Object var1) throws ReflectiveOperationException;

      String marketId(Object var1) throws ReflectiveOperationException;

      Object location(Object var1) throws ReflectiveOperationException;

      String locationName(Object var1) throws ReflectiveOperationException;
   }

   private record Fields(
      Field markets, Field locations, Field byId, Field byLocation, Field exposed, Field bucketExposed, Field snapshot, Field dirty, Field epoch
   ) {
   }

   private record Reader(Field primary, Field id, Field containing, Field name) {
   }

   static final class Row {
      Object market;
      Object primary;
      Object location;
      String id;
      String name;

      void clear() {
         this.market = this.primary = this.location = null;
         this.id = this.name = null;
      }
   }

   static final class Snapshot {
      Object list;
      Object locationSet;
      Object idMap;
      Object locationMap;
      Locale locale;
      long epoch;
      long rebuild;
      ReachIndexState.Row[] rows = new ReachIndexState.Row[0];
      int n;
      int blockedSlot = -1;
      Class<?> blockedType;
      final Thread owner = Thread.currentThread();
      volatile boolean valid;

      static ReachIndexState.Snapshot take(Object var0, ReachIndexState.Access var1, long var2, long var4, Object var6, Object var7, Object var8) throws ReflectiveOperationException {
         ReachIndexState.Snapshot var9 = new ReachIndexState.Snapshot();
         var9.fill(var0, var1, var2, var4, var6, var7, var8);
         return var9;
      }

      void fill(Object var1, ReachIndexState.Access var2, long var3, long var5, Object var7, Object var8, Object var9) throws ReflectiveOperationException {
         this.valid = false;
         this.list = this.locationSet = this.idMap = this.locationMap = this.locale = null;
         if (var1 != null && var1.getClass() == ArrayList.class) {
            ArrayList var10 = (ArrayList)var1;
            int var11 = var10.size();
            if (this.blockedSlot >= 0 && this.blockedSlot < var11) {
               Object var12 = var10.get(this.blockedSlot);
               if (var12 != null && var12.getClass() == this.blockedType) {
                  return;
               }
            }

            this.blockedSlot = -1;
            this.blockedType = null;
            if (this.rows.length < var11) {
               this.rows = Arrays.copyOf(this.rows, Math.max(var11, this.rows.length + this.rows.length / 2));
            }

            for (int var18 = var11; var18 < this.n; var18++) {
               this.rows[var18].clear();
            }

            this.n = 0;

            for (int var19 = 0; var19 < var11; var19++) {
               Object var13 = var10.get(var19);
               if (var13 == null) {
                  return;
               }

               if (var2 == ReachIndexState.EXACT && ReachIndexState.READERS.get(var13.getClass()).primary == null) {
                  this.blockedSlot = var19;
                  this.blockedType = var13.getClass();

                  for (ReachIndexState.Row var17 : this.rows) {
                     if (var17 != null) {
                        var17.clear();
                     }
                  }

                  this.n = 0;
                  return;
               }

               ReachIndexState.Row var14 = this.rows[var19];
               if (var14 == null) {
                  this.rows[var19] = var14 = new ReachIndexState.Row();
               }

               this.n = var19 + 1;
               var14.market = var13;
               var14.primary = var2.primary(var13);
               var14.location = var14.primary == null ? null : var2.location(var14.primary);
               var14.id = var2.marketId(var13);
               var14.name = var14.location == null ? null : var2.locationName(var14.location);
            }

            this.list = var1;
            this.locationSet = var7;
            this.idMap = var8;
            this.locationMap = var9;
            this.epoch = var3;
            this.rebuild = var5;
            this.locale = Locale.getDefault();
            this.valid = var10.size() == var11;
         }
      }

      boolean matches(Object var1, ReachIndexState.Access var2) throws ReflectiveOperationException {
         if (this.valid && var1 == this.list && this.locale.equals(Locale.getDefault())) {
            List var3 = (List)var1;
            if (var3.size() != this.n) {
               return false;
            } else {
               int var4 = 0;

               while (var4 < this.n) {
                  ReachIndexState.Row var5 = this.rows[var4];
                  if (var3.get(var4) == var5.market && var2.primary(var5.market) == var5.primary && Objects.equals(var2.marketId(var5.market), var5.id)) {
                     Object var6 = var5.primary == null ? null : var2.location(var5.primary);
                     if (var6 == var5.location && (var6 == null || Objects.equals(var2.locationName(var6), var5.name))) {
                        var4++;
                        continue;
                     }

                     return false;
                  }

                  return false;
               }

               return var3.size() == this.n;
            }
         } else {
            return false;
         }
      }
   }

   private static final class Unknown extends ReflectiveOperationException {
      @Override
      public Throwable fillInStackTrace() {
         return this;
      }
   }
}
