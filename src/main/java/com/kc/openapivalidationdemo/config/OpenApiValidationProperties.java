package com.kc.openapivalidationdemo.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

@ConfigurationProperties(prefix = "openapi.validation")
public class OpenApiValidationProperties {

    private List<SpecConfig> specs = new ArrayList<>();

    public List<SpecConfig> getSpecs() {
        return specs;
    }

    public void setSpecs(List<SpecConfig> specs) {
        this.specs = specs;
    }

    public static class SpecConfig {
        private String apiName;
        private String pathPattern;
        private String specLocation;

        public String getApiName() { return apiName; }
        public void setApiName(String apiName) { this.apiName = apiName; }

        public String getPathPattern() { return pathPattern; }
        public void setPathPattern(String pathPattern) { this.pathPattern = pathPattern; }

        public String getSpecLocation() { return specLocation; }
        public void setSpecLocation(String specLocation) { this.specLocation = specLocation; }
    }
}
