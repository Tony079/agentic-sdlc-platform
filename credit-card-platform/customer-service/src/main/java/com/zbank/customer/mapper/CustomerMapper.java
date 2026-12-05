package com.zbank.customer.mapper;

import com.zbank.customer.domain.CreditCardApplication;
import com.zbank.customer.domain.Customer;
import com.zbank.customer.domain.Employment;
import com.zbank.customer.domain.IdentityDocument;
import com.zbank.customer.dto.ApplicationResponse;
import com.zbank.customer.dto.CreditCardApplicationRequest;
import com.zbank.customer.dto.CustomerResponse;
import com.zbank.customer.dto.EmploymentDetailsRequest;
import com.zbank.customer.dto.IdentityDocumentRequest;
import com.zbank.customer.dto.PersonalDetailsRequest;
import com.zbank.customer.event.ApplicationSubmittedEvent;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/** Pure mapping functions between API DTOs, domain objects and Kafka events. */
public final class CustomerMapper {

    private CustomerMapper() {
    }

    public static Customer toCustomer(CreditCardApplicationRequest request) {
        PersonalDetailsRequest personal = request.personalDetails();
        return new Customer(
                personal.firstName().trim(),
                personal.lastName().trim(),
                personal.dateOfBirth(),
                normaliseEmail(personal.email()),
                personal.mobileNumber().trim(),
                personal.address().trim(),
                toEmployment(request.employmentDetails()),
                toIdentityDocument(request.identityDocument()));
    }

    public static Employment toEmployment(EmploymentDetailsRequest employment) {
        return new Employment(
                employment.employmentType(),
                trimToNull(employment.employerName()),
                trimToNull(employment.designation()),
                employment.annualSalary(),
                employment.existingCreditCards());
    }

    public static IdentityDocument toIdentityDocument(IdentityDocumentRequest document) {
        return new IdentityDocument(document.documentType(), normaliseDocumentNumber(document.documentNumber()));
    }

    public static String normaliseDocumentNumber(String documentNumber) {
        return documentNumber.trim().toUpperCase();
    }

    public static String normaliseEmail(String email) {
        return email.trim().toLowerCase();
    }

    public static ApplicationResponse toResponse(CreditCardApplication application) {
        return new ApplicationResponse(
                application.getId(),
                application.getCustomer().getId(),
                application.getStatus(),
                application.getSubmittedAt());
    }

    public static CustomerResponse toResponse(Customer customer) {
        Employment employment = customer.getEmployment();
        IdentityDocument document = customer.getIdentityDocument();
        return new CustomerResponse(
                customer.getId(),
                customer.getFirstName(),
                customer.getLastName(),
                customer.getDateOfBirth(),
                customer.getEmail(),
                customer.getMobileNumber(),
                customer.getAddress(),
                employment.getEmploymentType(),
                employment.getEmployerName(),
                employment.getDesignation(),
                employment.getAnnualSalary(),
                employment.getExistingCreditCards(),
                document.getDocumentType(),
                document.getMaskedNumber(),
                customer.getCreatedAt());
    }

    public static ApplicationSubmittedEvent toSubmittedEvent(CreditCardApplication application) {
        Customer customer = application.getCustomer();
        Employment employment = customer.getEmployment();
        return new ApplicationSubmittedEvent(
                UUID.randomUUID(),
                application.getId(),
                customer.getId(),
                customer.getFullName(),
                employment.getEmploymentType(),
                employment.getAnnualSalary(),
                employment.getExistingCreditCards(),
                customer.getIdentityDocument().getDocumentType(),
                customer.getIdentityDocument().getDocumentNumber(),
                Instant.now());
    }

    private static String trimToNull(String value) {
        return Optional.ofNullable(value).map(String::trim).filter(v -> !v.isEmpty()).orElse(null);
    }
}
