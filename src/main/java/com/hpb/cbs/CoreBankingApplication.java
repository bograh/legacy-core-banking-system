package com.hpb.cbs;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.web.servlet.support.SpringBootServletInitializer;
import org.springframework.context.annotation.ImportResource;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Harbor Point Bank - Core Banking System.
 *
 * Originally deployed as a WAR on WebSphere; moved to Spring Boot in 2018 (CBS-1020).
 * Still packaged as a WAR so it can be dropped into the shared Tomcat on the branch servers.
 */
@SpringBootApplication
@EnableScheduling
@ImportResource("classpath:legacy-context.xml")
public class CoreBankingApplication extends SpringBootServletInitializer {

    @Override
    protected SpringApplicationBuilder configure(SpringApplicationBuilder builder) {
        return builder.sources(CoreBankingApplication.class);
    }

    public static void main(String[] args) {
        SpringApplication.run(CoreBankingApplication.class, args);
    }
}
