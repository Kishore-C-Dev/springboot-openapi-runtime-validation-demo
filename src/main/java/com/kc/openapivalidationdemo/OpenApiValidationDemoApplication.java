package com.kc.openapivalidationdemo;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

import com.kc.openapivalidationdemo.config.OpenApiValidationProperties;

@SpringBootApplication
@EnableConfigurationProperties(OpenApiValidationProperties.class)
public class OpenApiValidationDemoApplication {

    public static void main(String[] args) {
        SpringApplication.run(OpenApiValidationDemoApplication.class, args);
    }
}
