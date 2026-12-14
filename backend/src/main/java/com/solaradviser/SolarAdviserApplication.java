package com.solaradviser;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class SolarAdviserApplication {

    public static void main(String[] args) {
        SpringApplication.run(SolarAdviserApplication.class, args);
    }
}
