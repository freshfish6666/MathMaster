package com.freshfish.mathmaster.imprint;

import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

import java.util.function.IntToDoubleFunction;

public enum ImprintDistribution {
    BERNOULLI("bernoulli", 0, 1, 1),
    BINOMIAL("binomial", 50, 1, 64),
    POISSON("poisson", 70, 16, 64),
    NORMAL("normal", 91, 32, 64);

    public static final int MAX_CORES = 64;
    public static final int CHART_TAIL = 12;

    private final String key;
    private final int minimumIq;
    private final int minimumCores;
    private final int maximumCores;

    ImprintDistribution(String key, int minimumIq, int minimumCores, int maximumCores) {
        this.key = key;
        this.minimumIq = minimumIq;
        this.minimumCores = minimumCores;
        this.maximumCores = maximumCores;
    }

    public String key() { return key; }
    public int minimumIq() { return minimumIq; }
    public int minimumCores() { return minimumCores; }
    public int maximumCores() { return maximumCores; }

    public boolean available(int iq, int cores) {
        return iq >= minimumIq && cores >= minimumCores && cores <= maximumCores;
    }

    public Parameters parameters(int iq, int cores) {
        if (!available(iq, cores)) throw new IllegalArgumentException("Unavailable imprint distribution");
        double baseProbability = Mth.clamp(iq, 0, 200) / 200.0;
        double mean = this == BERNOULLI ? baseProbability : baseProbability * (1 + (cores - 1) / 10.0);
        double probability = mean / cores;
        double binomialVariance = mean * (1 - probability);
        double variance = switch (this) {
            case BERNOULLI, BINOMIAL -> binomialVariance;
            case POISSON -> mean;
            case NORMAL -> 0.5 * binomialVariance;
        };
        return new Parameters(probability, mean, variance);
    }

    public int draw(int iq, int cores, RandomSource random) {
        Parameters parameters = parameters(iq, cores);
        return switch (this) {
            case BERNOULLI, BINOMIAL -> {
                int successes = 0;
                for (int i = 0; i < cores; i++) {
                    if (random.nextDouble() < parameters.probability()) successes++;
                }
                yield successes;
            }
            case POISSON -> {
                double threshold = Math.exp(-parameters.mean());
                double product = random.nextDouble();
                int count = 0;
                while (product > threshold) {
                    count++;
                    product *= random.nextDouble();
                }
                yield count;
            }
            case NORMAL -> roundedNormal(parameters, random);
        };
    }

    private static int roundedNormal(Parameters parameters, RandomSource random) {
        long rounded = Math.round(parameters.mean() + Math.sqrt(parameters.variance()) * random.nextGaussian());
        return (int) Math.clamp(rounded, 0, Integer.MAX_VALUE);
    }

    public Preview preview(int iq, int cores, int poolSize) {
        Parameters parameters = parameters(iq, cores);
        boolean choosingAffixes = poolSize > 0;
        int last = choosingAffixes ? poolSize : switch (this) {
            case BERNOULLI -> 1;
            case BINOMIAL -> Math.min(cores, CHART_TAIL);
            case POISSON, NORMAL -> CHART_TAIL;
        };
        IntToDoubleFunction survival = survival(cores, parameters);
        double[] masses = new double[last + 1];
        double previous = 1;
        for (int k = 0; k < last; k++) {
            double next = survival.applyAsDouble(k + 1);
            masses[k] = Math.max(0, previous - next);
            previous = next;
        }
        masses[last] = previous;

        double mean = parameters.mean();
        double variance = parameters.variance();
        if (choosingAffixes || this == NORMAL) {
            mean = 0;
            double secondMoment = 0;
            // Sum the survival probabilities of the actual integer result. Stop at the pool size
            // for affix counts or once the rounded normal tail is below numerical precision.
            for (int k = 1; !choosingAffixes || k <= poolSize; k++) {
                double tail = survival.applyAsDouble(k);
                if (tail < 1e-16) break;
                mean += tail;
                secondMoment += (2.0 * k - 1) * tail;
            }
            variance = Math.max(0, secondMoment - mean * mean);
        }
        boolean groupedTail = !choosingAffixes && switch (this) {
            case BERNOULLI -> false;
            case BINOMIAL -> cores > CHART_TAIL;
            case POISSON, NORMAL -> true;
        };
        return new Preview(masses, mean, variance, groupedTail);
    }

    private IntToDoubleFunction survival(int cores, Parameters parameters) {
        if (this == NORMAL) {
            double denominator = Math.sqrt(2 * parameters.variance());
            return k -> 0.5 * erfc((k - 0.5 - parameters.mean()) / denominator);
        }
        if (this == POISSON) {
            return k -> {
                double term = Math.exp(-parameters.mean());
                for (int i = 1; i <= k; i++) term *= parameters.mean() / i;
                double total = term;
                for (int i = k + 1; term > 1e-18; i++) {
                    term *= parameters.mean() / i;
                    total += term;
                }
                return Math.min(1, total);
            };
        }
        double[] masses = new double[cores + 1];
        masses[0] = 1;
        double p = parameters.probability();
        for (int trial = 1; trial <= cores; trial++) {
            for (int k = trial; k > 0; k--) masses[k] = masses[k] * (1 - p) + masses[k - 1] * p;
            masses[0] *= 1 - p;
        }
        for (int k = cores - 1; k > 0; k--) masses[k] += masses[k + 1];
        return k -> k > cores ? 0 : Math.min(1, masses[k]);
    }

    // Complementary error function approximation for the rounded normal CDF (error < 1.3e-7).
    private static double erfc(double x) {
        if (x == 0) return 1;
        double t = 1 / (1 + 0.5 * Math.abs(x));
        double polynomial = 0.17087277;
        for (double coefficient : new double[]{-0.82215223, 1.48851587, -1.13520398, 0.27886807,
                -0.18628806, 0.09678418, 0.37409196, 1.00002368}) {
            polynomial = coefficient + t * polynomial;
        }
        double value = t * Math.exp(-x * x - 1.26551223 + t * polynomial);
        return x < 0 ? 2 - value : value;
    }

    public record Parameters(double probability, double mean, double variance) {}
    public record Preview(double[] masses, double mean, double variance, boolean groupedTail) {}
}
