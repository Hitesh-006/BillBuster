package com.billbuster.integration;

import com.billbuster.model.Bill;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Member 4: checks the prediction maths. Run with: mvn test */
class TrendPredictorTest {

    private static List<Bill> bills(double ratePerUnit, double... units) {
        List<Bill> list = new ArrayList<>();
        for (double u : units) {
            Bill b = new Bill();
            b.setUnits(u);
            b.setAmount(u * ratePerUnit);
            list.add(b);
        }
        return list;
    }

    @Test
    void flatUsagePredictsTheSameAgain() {
        UsagePredictor.Result r = new TrendPredictor().predict(bills(7, 150, 150, 150, 150, 150, 150));
        assertEquals(150.0, r.predictedUnits());
        assertEquals(1050.0, r.predictedAmount());
    }

    @Test
    void risingUsagePredictsHigherThanTheAverage() {
        // +10 units every month: the trend line says 210 next, the weighted average says ~193
        UsagePredictor.Result r = new TrendPredictor().predict(bills(7, 150, 160, 170, 180, 190, 200));
        assertTrue(r.predictedUnits() > 195 && r.predictedUnits() < 210, "got " + r.predictedUnits());
        assertEquals("moving-average + linear-trend", r.method());
    }

    @Test
    void linearRegressionContinuesAStraightLine() {
        assertEquals(70.0, TrendPredictor.linearNext(new double[] {10, 20, 30, 40, 50, 60}), 1e-9);
    }

    @Test
    void shortHistoryUsesTheMovingAverageOnly() {
        UsagePredictor.Result r = new TrendPredictor().predict(bills(5, 100, 130));
        // weights 2 (latest) and 1: (130*2 + 100) / 3 = 120
        assertEquals(120.0, r.predictedUnits());
        assertEquals(600.0, r.predictedAmount());
        assertEquals("weighted-moving-average", r.method());
    }

    @Test
    void neverPredictsNegativeUsage() {
        UsagePredictor.Result r = new TrendPredictor().predict(bills(7, 300, 200, 100, 20, 5, 0));
        assertTrue(r.predictedUnits() >= 0);
    }
}
