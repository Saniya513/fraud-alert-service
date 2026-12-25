package io.github.saniya513.fraudalert;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class FraudAlertApplication {

    public static void main(String[] args) {
        SpringApplication.run(FraudAlertApplication.class, args);
    }
}
