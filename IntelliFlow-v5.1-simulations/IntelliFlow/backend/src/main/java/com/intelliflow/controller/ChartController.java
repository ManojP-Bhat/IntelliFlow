package com.intelliflow.controller;

import com.intelliflow.service.ChartService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * GET /api/charts/growth                         Big-O growth curves
 * GET /api/charts/algorithms?n=1000              complexity table + steps at n
 * GET /api/charts/compare?algorithms=A,B,C       compare chosen algorithms
 */
@RestController
@RequestMapping("/api/charts")
public class ChartController {

    private final ChartService chartService;

    public ChartController(ChartService chartService) {
        this.chartService = chartService;
    }

    @GetMapping("/growth")
    public Map<String, Object> growth() {
        return chartService.growth();
    }

    @GetMapping("/algorithms")
    public Map<String, Object> algorithms(@RequestParam(defaultValue = "1000") int n) {
        return chartService.algorithms(n);
    }

    @GetMapping("/compare")
    public Map<String, Object> compare(@RequestParam(required = false) String algorithms) {
        List<String> names = algorithms == null || algorithms.isBlank() ? null : Arrays.asList(algorithms.split(","));
        return chartService.compare(names);
    }
}
