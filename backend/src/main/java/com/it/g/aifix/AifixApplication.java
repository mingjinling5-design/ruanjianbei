package com.it.g.aifix;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
@MapperScan("com.it.g.aifix.mapper")
public class AifixApplication {

    public static void main(String[] args) {
        SpringApplication.run(AifixApplication.class, args);
    }

}
