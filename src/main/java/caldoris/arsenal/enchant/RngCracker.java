package caldoris.arsenal.enchant;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;

public final class RngCracker {
    private RngCracker() {
    }

    private static final long MULT = 0x5deece66dL;
    private static final long ADD = 0xbL;
    private static final long MASK = (1L << 48) - 1;
    private static final BigInteger M = BigInteger.ONE.shiftLeft(48);

    public static final double MAX_ERROR = 0.00883889;

    public static long solve(double[] obs, int firstDraw, int stride, double maxError) {
        int n = obs.length;
        if (n < 6) return -1;

        BigInteger a = BigInteger.valueOf(MULT);
        BigInteger[] r = new BigInteger[n];
        BigInteger[] d = new BigInteger[n];
        BigInteger aS = BigInteger.ONE, cS = BigInteger.ZERO;
        for (int i = 0; i < stride; i++) {
            aS = aS.multiply(a).mod(M);
            cS = cS.multiply(a).add(BigInteger.valueOf(ADD)).mod(M);
        }
        r[0] = BigInteger.ONE;
        d[0] = BigInteger.ZERO;
        for (int k = 1; k < n; k++) {
            r[k] = r[k - 1].multiply(aS).mod(M);
            d[k] = d[k - 1].multiply(aS).add(cS).mod(M);
        }

        BigInteger[][] basis = new BigInteger[n][n];
        for (int i = 0; i < n; i++) for (int j = 0; j < n; j++) basis[i][j] = BigInteger.ZERO;
        for (int j = 0; j < n; j++) basis[0][j] = r[j];
        for (int i = 1; i < n; i++) basis[i][i] = M;

        lll(basis);

        double[] target = new double[n];
        for (int k = 0; k < n; k++) {
            double y = obs[k] * 281474976710656.0;
            double t = y - d[k].doubleValue();
            target[k] = t;
        }
        BigInteger[] closest = babai(basis, target);
        BigInteger z = closest[0].mod(M);

        double tolerance = maxError * 281474976710656.0 * 1.02 + 4;
        for (int k = 0; k < n; k++) {
            BigInteger s = r[k].multiply(z).add(d[k]).mod(M);
            double sv = s.doubleValue();
            double y = obs[k] * 281474976710656.0;
            double diff = Math.abs(sv - y);
            diff = Math.min(diff, 281474976710656.0 - diff);
            if (diff > tolerance) return -1;
        }
        return z.longValue() & MASK;
    }

    public static long advance(long state, long n) {
        for (long i = 0; i < n; i++) state = (state * MULT + ADD) & MASK;
        return state;
    }

    private static double[] toDouble(BigInteger[] v) {
        double[] out = new double[v.length];
        for (int i = 0; i < v.length; i++) out[i] = v[i].doubleValue();
        return out;
    }

    private static double dot(double[] a, double[] b) {
        double s = 0;
        for (int i = 0; i < a.length; i++) s += a[i] * b[i];
        return s;
    }

    private static void lll(BigInteger[][] b) {
        int n = b.length;
        double[][] bs = new double[n][];
        double[][] gs = new double[n][];
        double[][] mu = new double[n][n];
        double[] norm = new double[n];

        for (int i = 0; i < n; i++) bs[i] = toDouble(b[i]);
        computeGs(bs, gs, mu, norm, 0);

        int k = 1;
        int guard = 0;
        while (k < n && guard++ < 2_000_000) {
            for (int j = k - 1; j >= 0; j--) {
                long q = Math.round(mu[k][j]);
                if (q != 0) {
                    BigInteger bq = BigInteger.valueOf(q);
                    for (int c = 0; c < n; c++) b[k][c] = b[k][c].subtract(bq.multiply(b[j][c]));
                    bs[k] = toDouble(b[k]);
                    computeGs(bs, gs, mu, norm, k);
                }
            }
            if (norm[k] >= (0.75 - mu[k][k - 1] * mu[k][k - 1]) * norm[k - 1]) {
                k++;
            } else {
                BigInteger[] tmp = b[k];
                b[k] = b[k - 1];
                b[k - 1] = tmp;
                double[] t2 = bs[k];
                bs[k] = bs[k - 1];
                bs[k - 1] = t2;
                computeGs(bs, gs, mu, norm, k - 1);
                k = Math.max(k - 1, 1);
            }
        }
    }

    private static void computeGs(double[][] bs, double[][] gs, double[][] mu, double[] norm, int from) {
        int n = bs.length;
        for (int i = from; i < n; i++) {
            double[] v = bs[i].clone();
            for (int j = 0; j < i; j++) {
                mu[i][j] = dot(bs[i], gs[j]) / norm[j];
                for (int c = 0; c < v.length; c++) v[c] -= mu[i][j] * gs[j][c];
            }
            gs[i] = v;
            norm[i] = dot(v, v);
            mu[i][i] = 1;
        }
    }

    private static BigInteger[] babai(BigInteger[][] b, double[] target) {
        int n = b.length;
        double[][] bs = new double[n][];
        double[][] gs = new double[n][];
        double[][] mu = new double[n][n];
        double[] norm = new double[n];
        for (int i = 0; i < n; i++) bs[i] = toDouble(b[i]);
        computeGs(bs, gs, mu, norm, 0);

        double[] t = target.clone();
        BigInteger[] result = new BigInteger[n];
        for (int c = 0; c < n; c++) result[c] = BigInteger.ZERO;
        for (int i = n - 1; i >= 0; i--) {
            long q = Math.round(dot(t, gs[i]) / norm[i]);
            if (q != 0) {
                BigInteger bq = BigInteger.valueOf(q);
                for (int c = 0; c < n; c++) {
                    result[c] = result[c].add(bq.multiply(b[i][c]));
                    t[c] -= (double) q * bs[i][c];
                }
            }
        }
        return result;
    }
}
