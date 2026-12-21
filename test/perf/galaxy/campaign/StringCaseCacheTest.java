package perf.galaxy.campaign;

import perf.galaxy.test.TestRunner;

public final class StringCaseCacheTest {
    private StringCaseCacheTest() { }

    public static void register(final TestRunner runner) {
        runner.run("string case cache: upper and lower buckets are independent", StringCaseCacheTest::independent);
        runner.run("string case cache: null and empty are not cached", StringCaseCacheTest::invalid);
    }

    private static void independent() {
        String source = new String("alpha");
        String upper = "Alpha";
        String lower = "aLpha";
        StringCaseCache.put(source, upper);
        if (!upper.equals(StringCaseCache.get(new String("alpha")))) throw new AssertionError("upper lookup");
        if (StringCaseCache.getLower(source) != null) throw new AssertionError("lower bucket polluted");
        StringCaseCache.putLower(source, lower);
        if (!lower.equals(StringCaseCache.getLower(new String("alpha")))) throw new AssertionError("lower lookup");
        if (!upper.equals(StringCaseCache.get(source))) throw new AssertionError("upper changed by lower");
    }

    private static void invalid() {
        StringCaseCache.put(null, "X");
        StringCaseCache.put("", "X");
        StringCaseCache.put("beta", null);
        StringCaseCache.putLower(null, "x");
        if (StringCaseCache.get(null) != null || StringCaseCache.get("") != null) throw new AssertionError("invalid get");
        if (StringCaseCache.getLower(null) != null || StringCaseCache.getLower("") != null) throw new AssertionError("invalid lower get");
    }
}
