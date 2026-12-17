package com.billbuster.integration;

import com.billbuster.model.Bill;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * MEMBER 4 (AI & Smart Analytics): predicts next month's usage and amount.
 *
 * Two simple models are combined:
 *  - a weighted moving average of the last 3 months (latest month counts most), which follows the
 *    recent level, and
 *  - a linear regression (least squares line) through the last 6 months, which follows the trend
 *    (for example usage rising every month in summer).
 * With 4 or more months the two are averaged; with fewer months the moving average is used alone.
 * The amount is the predicted units times the recent cost per unit, so tariff changes are followed too.
 */
@Component
@Primary
public class TrendPredictor implements UsagePredictor {

    static final int TREND_MONTHS = 6;

    @Override
    public Result predict(List<Bill> history) {
        double[] units = history.stream().mapToDouble(b -> b.getUnits() == null ? 0 : b.getUnits()).toArray();
        double average = weightedAverage(units);

        double predicted;
        String method;
        if (units.length >= 4) {
            double trend = Math.max(0, linearNext(units));
            predicted = (average + trend) / 2;
            method = "moving-average + linear-trend";
        } else {
            predicted = average;
            method = "weighted-moving-average";
        }
        return new Result(round(predicted), round(predicted * costPerUnit(history)), method);
    }

    /** Weighted average of the last 3 values: weights 3, 2, 1 (newest first). */
    static double weightedAverage(double[] v) {
        int window = Math.min(3, v.length);
        double sum = 0, weights = 0;
        for (int i = 0; i < window; i++) {
            double w = window - i;
            sum += v[v.length - 1 - i] * w;
            weights += w;
        }
        return weights == 0 ? 0 : sum / weights;
    }

    /** Fits y = a + b·x through the last 6 values (x = 0..n-1) and returns the value at x = n. */
    static double linearNext(double[] v) {
        int n = Math.min(TREND_MONTHS, v.length);
        int start = v.length - n;
        double sumX = 0, sumY = 0, sumXY = 0, sumXX = 0;
        for (int i = 0; i < n; i++) {
            double y = v[start + i];
            sumX += i;
            sumY += y;
            sumXY += i * y;
            sumXX += (double) i * i;
        }
        double denominator = n * sumXX - sumX * sumX;
        if (denominator == 0) return sumY / n;
        double slope = (n * sumXY - sumX * sumY) / denominator;
        double intercept = (sumY - slope * sumX) / n;
        return intercept + slope * n;
    }

    /** Average rupees per unit over the last 3 bills that have both values. */
    static double costPerUnit(List<Bill> history) {
        double sum = 0;
        int count = 0;
        for (int i = history.size() - 1; i >= 0 && count < 3; i--) {
            Bill b = history.get(i);
            if (b.getAmount() != null && b.getUnits() != null && b.getUnits() > 0) {
                sum += b.getAmount() / b.getUnits();
                count++;
            }
        }
        return count == 0 ? 0 : sum / count;
    }

    private static double round(double v) {
        return Math.round(v * 100.0) / 100.0;
    }
}
