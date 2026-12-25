package io.github.saniya513.fraudalert.api;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import io.github.saniya513.fraudalert.domain.AlertStatus;
import io.github.saniya513.fraudalert.service.AlertService;
import io.github.saniya513.fraudalert.service.AlertService.AlertView;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

@RestController
@RequestMapping("/api/v1/alerts")
@Tag(name = "Alerts")
public class AlertController {

    public record AlertPage(List<AlertView> items, int page, int size, long totalItems) { }

    private final AlertService service;

    public AlertController(AlertService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Alerts with one status, riskiest first")
    public AlertPage list(@RequestParam(defaultValue = "Open") String status,
                          @RequestParam(defaultValue = "0") @Min(0) int page,
                          @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        var result = service.list(AlertStatus.fromLabel(status), page, size);
        return new AlertPage(result.getContent(), page, size, result.getTotalElements());
    }
}
