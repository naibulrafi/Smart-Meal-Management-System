package com.smartmeal;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Entry point of the Spring Boot backend.
 *
 * <p>
 * Start it with:
 * </p>
 * 
 * <pre>
 *   mvn spring-boot:run                      (dev profile, H2 in-memory DB)
 *   mvn spring-boot:run "-Dspring-boot.run.profiles=mysql"
 * </pre>
 *
 * <p>
 * The REST API is then available at {@code http://localhost:8080/api/...}.
 * </p>
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class SmartMealApplication {

    public static void main(String[] args) {
        SpringApplication.run(SmartMealApplication.class, args);
    }
}
