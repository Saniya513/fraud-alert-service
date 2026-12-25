package io.github.saniya513.fraudalert.security;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** The shared key the Money Transfer app sends. Comes from the FRAUD_API_KEY environment variable. */
@Validated
@ConfigurationProperties(prefix = "fraud.security")
public record SecurityProperties(
        @NotBlank(message = "set the FRAUD_API_KEY environment variable")
        @Size(min = 16, message = "FRAUD_API_KEY must be at least 16 characters")
        String apiKey) {
}
