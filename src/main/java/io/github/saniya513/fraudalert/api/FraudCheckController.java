package io.github.saniya513.fraudalert.api;

import java.util.UUID;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.github.saniya513.fraudalert.service.FraudCheckService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/fraud-checks")
@Tag(name = "Fraud checks")
public class FraudCheckController {

    private final FraudCheckService service;

    public FraudCheckController(FraudCheckService service) {
        this.service = service;
    }

    @PostMapping
    @Operation(summary = "Judge one transfer",
            description = "Returns Allow, Hold or Reject with the reasons. Asking again with the same transferId returns the saved answer.")
    public FraudCheckResponse check(@Valid @RequestBody FraudCheckRequest request) {
        return FraudCheckResponse.from(service.check(request.toTransfer()));
    }

    @GetMapping("/{transferId}")
    @Operation(summary = "The saved verdict for one transfer")
    public FraudCheckResponse get(@PathVariable UUID transferId) {
        return FraudCheckResponse.from(service.get(transferId));
    }

    @PostMapping("/{transferId}/outcome")
    @Operation(summary = "Report what finally happened",
            description = "Completed or Reversed, after an admin decides. Closes the alert, and reversed money stops counting toward the daily total.")
    public FraudCheckResponse outcome(@PathVariable UUID transferId, @Valid @RequestBody OutcomeRequest request) {
        var decidedAt = request.decidedAt() == null ? null : request.decidedAt().toInstant();
        return FraudCheckResponse.from(service.recordOutcome(transferId, request.status(), decidedAt));
    }
}
