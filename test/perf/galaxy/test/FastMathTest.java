package perf.galaxy.test;

import perf.galaxy.math.FastMath;
import perf.galaxy.math.MathBits;

public final class FastMathTest {
    private FastMathTest() {
    }

    public static void register(TestRunner runner) {
        runner.run("math: hypot fast path matches Math.hypot", FastMathTest::hypot);
        runner.run("math: normalizeAngle matches float modulo semantics", FastMathTest::normalizeAngle);
        runner.run("math: MathBits power helpers", FastMathTest::bits);
    }

    private static void hypot() {
        double[] values = { 0, 1, -1, 3.5, -7.25, 1e-160, 1e160 };
        for (double x : values) for (double y : values) {
            double expected = Math.hypot(x, y);
            double actual = FastMath.hypot(x, y);
            check(Math.abs(expected - actual) <= Math.max(1e-12 * Math.max(1, expected), 1e-15), "hypot " + x + "," + y);
        }
    }

    private static void normalizeAngle() {
        float[] values = { 0f, -0.0f, 1f, -1f, 360f, -360f, 361f, -361f, 720f, -720f, 1e8f, -1e8f };
        for (float value : values) {
            float expected = ((value % 360f) + 360f) % 360f;
            float actual = FastMath.normalizeAngle(value);
            check(Float.compare(expected, actual) == 0 || Math.abs(expected - actual) < 1e-4f, "angle " + value + " expected=" + expected + " actual=" + actual);
        }
        check(Float.isNaN(FastMath.normalizeAngle(Float.NaN)), "NaN");
        check(Float.isNaN(FastMath.normalizeAngle(Float.POSITIVE_INFINITY)), "Inf");
    }

    private static void bits() {
        check(MathBits.nextPowerOfTwo(1) == 1 && MathBits.nextPowerOfTwo(9) == 16, "nextPowerOfTwo");
        check(MathBits.ceilLog2(1) == 0 && MathBits.ceilLog2(9) == 4, "ceilLog2");
        check(MathBits.growPowerOfTwo(8, 17) == 32 && MathBits.growPowerOfTwo(64, 17) == 64, "grow");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
