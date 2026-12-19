package perf.galaxy.test;

import java.util.Arrays;
import perf.galaxy.index.EntityIdIndex;

public final class EntityIdIndexTest {
    private EntityIdIndexTest() {
    }

    public static void register(TestRunner runner) {
        runner.run("entity index: exact and folded lookups", EntityIdIndexTest::lookups);
        runner.run("entity index: duplicate rejection", EntityIdIndexTest::duplicates);
        runner.run("entity index: remove and reuse", EntityIdIndexTest::removeAndReuse);
        runner.run("entity index: rebuild rollback", EntityIdIndexTest::rebuildRollback);
        runner.run("entity index: null id", EntityIdIndexTest::nullId);
    }

    private static void lookups() {
        EntityIdIndex<Entity> index = new EntityIdIndex<Entity>(Entity::id);
        Entity alpha = new Entity("Alpha");
        Entity beta = new Entity("Beta");
        check(index.put(alpha), "put alpha");
        check(index.put(beta), "put beta");
        check(index.size() == 2, "size after two puts");
        check(index.getExact("Alpha") == alpha, "exact lookup");
        check(index.getExact("alpha") == null, "exact lookup is case-sensitive");
        check(index.getCaseInsensitive("ALPHA") == alpha, "folded lookup alpha");
        check(index.getCaseInsensitive("beta") == beta, "folded lookup beta");
        check(index.getCaseInsensitive("missing") == null, "missing folded lookup");
        check(index.contains(alpha), "member check");
    }

    private static void duplicates() {
        EntityIdIndex<Entity> index = new EntityIdIndex<Entity>(Entity::id);
        Entity alpha = new Entity("Alpha");
        check(index.put(alpha), "put alpha");
        check(!index.put(new Entity("Alpha")), "duplicate exact key must be rejected");
        check(!index.put(new Entity("alpha")), "case-folded duplicate must be rejected");
        check(index.size() == 1, "duplicates must not change size");
        check(index.getExact("Alpha") == alpha, "original mapping must survive");
        check(index.put(new Entity("Beta")), "unrelated key must be accepted");
        check(!index.put(new Entity("BETA")), "folded duplicate for second key must be rejected");
        check(index.size() == 2, "size after rejected duplicates");
    }

    private static void removeAndReuse() {
        EntityIdIndex<Entity> index = new EntityIdIndex<Entity>(Entity::id);
        Entity alpha = new Entity("Alpha");
        Entity beta = new Entity("Beta");
        index.put(alpha);
        index.put(beta);
        check(index.remove(alpha), "remove present member");
        check(!index.remove(alpha), "remove absent member");
        check(index.getExact("Alpha") == null, "exact key removed");
        check(index.getCaseInsensitive("alpha") == null, "folded key removed");
        check(index.size() == 1, "size after remove");
        check(index.put(new Entity("Alpha")), "removed key can be reused");
        check(index.size() == 2, "size after reuse");
        index.clear();
        check(index.size() == 0, "clear empties index");
        check(!index.contains(beta), "clear removes membership");
    }

    private static void rebuildRollback() {
        EntityIdIndex<Entity> index = new EntityIdIndex<Entity>(Entity::id);
        Entity alpha = new Entity("Alpha");
        Entity beta = new Entity("Beta");
        Entity gamma = new Entity("Gamma");
        check(index.rebuild(Arrays.asList(alpha, beta, gamma)), "unique rebuild");
        check(index.size() == 3, "size after rebuild");
        check(index.getCaseInsensitive("gamma") == gamma, "rebuilt folded lookup");
        check(!index.rebuild(Arrays.asList(alpha, new Entity("Alpha"), beta)), "duplicate rebuild must fail");
        check(index.size() == 0, "failed rebuild must clear partial state");
        check(index.rebuild(Arrays.asList(beta)), "rebuild after failure");
        check(index.size() == 1 && index.getExact("Beta") == beta, "second rebuild works");
    }

    private static void nullId() {
        EntityIdIndex<Entity> index = new EntityIdIndex<Entity>(Entity::id);
        Entity entity = new Entity(null);
        check(index.put(entity), "null id is allowed for exact lookup");
        check(index.getExact(null) == entity, "exact null lookup");
        check(index.getCaseInsensitive("anything") == null, "folded lookup ignores null key");
        check(!index.put(new Entity(null)), "duplicate null key must be rejected");
        check(index.remove(entity), "remove null-id member");
        check(index.getExact(null) == null, "null key removed");
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static final class Entity {
        private final String id;

        Entity(String id) {
            this.id = id;
        }

        String id() {
            return id;
        }
    }
}
