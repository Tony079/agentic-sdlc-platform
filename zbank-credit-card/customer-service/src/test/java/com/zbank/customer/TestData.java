package com.zbank.customer;

import com.zbank.customer.api.dto.CreateCustomerRequest;
import com.zbank.customer.api.dto.EmploymentDetails;
import com.zbank.customer.api.dto.IdentityDocument;
import com.zbank.customer.api.dto.PersonalDetails;
import com.zbank.customer.domain.EmploymentType;
import com.zbank.customer.domain.IdentityDocumentType;

import java.math.BigDecimal;
import java.time.LocalDate;

public final class TestData {

    private TestData() {
    }

    public static PersonalDetails personal(LocalDate dateOfBirth, String email) {
        return new PersonalDetails("Jane", "Doe", dateOfBirth, email, "+14155550123", "1 Main Street, Springfield");
    }

    public static EmploymentDetails employment(EmploymentType type, String employer) {
        return new EmploymentDetails(type, employer, new BigDecimal("85000.00"), 1);
    }

    public static IdentityDocument document(String number) {
        return new IdentityDocument(IdentityDocumentType.PASSPORT, number);
    }

    public static CreateCustomerRequest validRequest() {
        return validRequest("jane.doe@example.com", "ab1234567");
    }

    public static CreateCustomerRequest validRequest(String email, String documentNumber) {
        return new CreateCustomerRequest(
                personal(LocalDate.of(1990, 5, 20), email),
                employment(EmploymentType.SALARIED, "Acme Corp"),
                document(documentNumber));
    }
}
