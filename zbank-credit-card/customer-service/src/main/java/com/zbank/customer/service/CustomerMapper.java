package com.zbank.customer.service;

import com.zbank.customer.api.dto.CreateCustomerRequest;
import com.zbank.customer.api.dto.CustomerResponse;
import com.zbank.customer.domain.Customer;
import com.zbank.customer.domain.CustomerStatus;
import com.zbank.customer.event.CustomerCreatedEvent;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

@Component
public class CustomerMapper {

    private final Clock clock;
    private final Supplier<UUID> idGenerator;

    public CustomerMapper(Clock clock, Supplier<UUID> idGenerator) {
        this.clock = clock;
        this.idGenerator = idGenerator;
    }

    public Customer toNewCustomer(CreateCustomerRequest request) {
        var personal = request.personalDetails();
        var employment = request.employmentDetails();
        var document = request.identityDocument();
        return Customer.builder()
                .id(idGenerator.get())
                .firstName(personal.firstName().trim())
                .lastName(personal.lastName().trim())
                .dateOfBirth(personal.dateOfBirth())
                .email(normaliseEmail(personal.email()))
                .phone(personal.phone())
                .address(personal.address().trim())
                .employmentType(employment.employmentType())
                .employerName(Optional.ofNullable(employment.employerName()).map(String::trim).orElse(null))
                .annualSalary(employment.annualSalary())
                .existingCardsCount(employment.existingCardsCount())
                .documentType(document.documentType())
                .documentNumber(normaliseDocumentNumber(document.documentNumber()))
                .status(CustomerStatus.APPLICATION_SUBMITTED)
                .createdAt(Instant.now(clock))
                .build();
    }

    public CustomerResponse toResponse(Customer customer) {
        return new CustomerResponse(
                customer.getId(),
                customer.getFirstName() + " " + customer.getLastName(),
                customer.getEmail(),
                customer.getEmploymentType(),
                customer.getDocumentType(),
                DataMasking.mask(customer.getDocumentNumber()),
                customer.getStatus(),
                customer.getCreatedAt());
    }

    public CustomerCreatedEvent toCreatedEvent(Customer customer) {
        return new CustomerCreatedEvent(
                idGenerator.get(),
                CustomerCreatedEvent.EVENT_TYPE,
                CustomerCreatedEvent.EVENT_VERSION,
                Instant.now(clock),
                customer.getId(),
                customer.getEmploymentType(),
                customer.getAnnualSalary(),
                customer.getExistingCardsCount(),
                customer.getDocumentType(),
                DataMasking.mask(customer.getDocumentNumber()));
    }

    static String normaliseEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    static String normaliseDocumentNumber(String documentNumber) {
        return documentNumber.trim().toUpperCase(Locale.ROOT);
    }
}
