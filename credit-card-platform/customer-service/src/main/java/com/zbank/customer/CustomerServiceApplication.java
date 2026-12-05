package com.zbank.customer;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Customer Service - entry point of the Z Bank credit card journey.
 *
 * <p>Owns customer onboarding data (basic, employment and identity information) and the
 * lifecycle of a credit card application. It publishes an application-submitted event to Kafka
 * and keeps the customer's credit score and application status in sync by consuming events
 * from the Credit Rating Service and the Card Service.
 */
@SpringBootApplication
public class CustomerServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(CustomerServiceApplication.class, args);
    }
}
