package com.dev.resume_screener;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class ResumeScreenerApplication {
    public static void main(String[] args) { SpringApplication.run(ResumeScreenerApplication.class, args); }
}
