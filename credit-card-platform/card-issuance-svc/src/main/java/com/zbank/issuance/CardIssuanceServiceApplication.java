package com.zbank.issuance;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class CardIssuanceServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(CardIssuanceServiceApplication.class, args);
    }
}
