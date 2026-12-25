package io.github.saniya513.fraudalert.api;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.github.saniya513.fraudalert.rules.Decision;
import io.github.saniya513.fraudalert.rules.FraudRulesProperties;
import io.github.saniya513.fraudalert.rules.RuleEngine;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/v1/rules")
@Tag(name = "Rules")
public class RuleController {

    public record RuleInfo(String code, String description, Decision action, int points) { }

    public record RuleSet(String version, List<RuleInfo> rules) { }

    private final RuleEngine engine;
    private final FraudRulesProperties properties;

    public RuleController(RuleEngine engine, FraudRulesProperties properties) {
        this.engine = engine;
        this.properties = properties;
    }

    @GetMapping
    @Operation(summary = "The active rules, their limits and the rule set version")
    public RuleSet rules() {
        return new RuleSet(properties.version(), engine.rules().stream()
                .map(r -> new RuleInfo(r.code(), r.description(), r.action(), r.points()))
                .toList());
    }
}
