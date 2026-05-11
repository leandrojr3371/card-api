package com.hyperativa.card.infrastructure.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class SwaggerConfig {

    @Bean
    public OpenAPI openAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Card Management API")
                        .description("""
                            API for secure credit card number management.
                            
                            Features:
                            - JWT Authentication
                            - AES-256 card number encryption
                            - Single card insertion
                            - Bulk insertion via TXT file upload
                            - Async processing via Kafka
                            - Card lookup by number
                            """)
                        .version("1.0.0")
                        .contact(new Contact()
                                .name("Hyperativa")
                                .email("contact@hyperativa.com"))
                        .license(new License()
                                .name("Private")))
                // Apply JWT security globally to all endpoints
                .addSecurityItem(new SecurityRequirement().addList("bearerAuth"))
                .components(new Components()
                        .addSecuritySchemes("bearerAuth", new SecurityScheme()
                                .name("bearerAuth")
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .description("Enter your JWT token. Get it from POST /api/v1/auth/login")));
    }
}
