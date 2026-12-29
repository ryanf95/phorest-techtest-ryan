package com.fruitmachine.web;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import org.springframework.context.annotation.Configuration;

@Configuration
@OpenAPIDefinition(
        info = @Info(
                title = "Virtual Fruit Machine API",
                version = "1.0.0",
                description = "Configurable Spring Boot REST service for playing and managing virtual fruit machines."
        )
)
public class OpenApiConfig {
}
