package com.zbank.customer;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Customer Service - entry point of the Z Bank credit card journey.
 *
 * <p>Captures a new customer's credit card application (basic, address, employment and identity
 * information), stores it and publishes an application-submitted event to Kafka so that the
 * Credit Rating Service can run the credit check.
 */
@SpringBootApplication
public class CustomerServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(CustomerServiceApplication.class, args);
    }
}
