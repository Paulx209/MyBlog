package cn.timothy.blog.api;

import cn.timothy.blog.api.dto.DashboardMetricsResponse;
import cn.timothy.blog.service.DashboardMetricsService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/dashboard")
public class AdminDashboardController {

    private final DashboardMetricsService dashboardMetricsService;

    public AdminDashboardController(DashboardMetricsService dashboardMetricsService) {
        this.dashboardMetricsService = dashboardMetricsService;
    }

    @GetMapping
    DashboardMetricsResponse metrics() {
        return dashboardMetricsService.metrics();
    }
}
