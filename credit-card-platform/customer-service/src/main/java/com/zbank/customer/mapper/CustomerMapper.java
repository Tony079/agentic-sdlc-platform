package com.zbank.customer.mapper;

import com.zbank.customer.domain.Address;
import com.zbank.customer.domain.CreditCardApplication;
import com.zbank.customer.domain.Customer;
import com.zbank.customer.domain.Employment;
import com.zbank.customer.domain.IdentityDocument;
import com.zbank.customer.dto.AddressRequest;
import com.zbank.customer.dto.AddressResponse;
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
                toAddress(personal.address()),
                toEmployment(request.employmentDetails()),
                toIdentityDocument(request.identityDocument()));
    }

    public static Address toAddress(AddressRequest address) {
        return new Address(
                address.addressLine1().trim(),
                trimToNull(address.addressLine2()),
                address.city().trim(),
                address.state().trim(),
                address.postalCode().trim().toUpperCase(),
                address.country().trim());
    }

    public static AddressResponse toResponse(Address address) {
        return new AddressResponse(
                address.getAddressLine1(),
                address.getAddressLine2(),
                address.getCity(),
                address.getState(),
                address.getPostalCode(),
                address.getCountry());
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
                toResponse(customer.getAddress()),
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
