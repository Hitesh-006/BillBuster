package com.billbuster.controller;

import com.billbuster.dto.Dtos.*;
import com.billbuster.service.AlertService;
import com.billbuster.service.DashboardService;
import com.billbuster.service.DemoDataService;
import com.billbuster.service.PredictionService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** Dashboard, predictions, alerts and demo data. */
@RestController
@RequestMapping("/api")
public class InsightController {

    private final DashboardService dashboardService;
    private final PredictionService predictionService;
    private final AlertService alertService;
    private final DemoDataService demoDataService;

    public InsightController(DashboardService dashboardService, PredictionService predictionService,
                             AlertService alertService, DemoDataService demoDataService) {
        this.dashboardService = dashboardService;
        this.predictionService = predictionService;
        this.alertService = alertService;
        this.demoDataService = demoDataService;
    }

    @GetMapping("/dashboard")
    public DashboardResponse dashboard() {
        return dashboardService.get();
    }

    @GetMapping("/predictions/{connectionId}")
    public PredictionResponse predict(@PathVariable Long connectionId) {
        return predictionService.predictNext(connectionId);
    }

    @GetMapping("/alerts")
    public List<AlertResponse> alerts() {
        return alertService.list();
    }

    @PutMapping("/alerts/{id}/read")
    public AlertResponse markRead(@PathVariable Long id) {
        return alertService.markRead(id);
    }

    @PutMapping("/alerts/read-all")
    public Map<String, String> markAllRead() {
        alertService.markAllRead();
        return Map.of("status", "ok");
    }

    /** Adds 12 months of sample electricity + water bills to your account (for testing and the demo). */
    @PostMapping("/demo/seed")
    public Map<String, Object> seed() {
        return Map.of("billsCreated", demoDataService.seed());
    }
}
