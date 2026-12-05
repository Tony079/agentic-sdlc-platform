package com.zbank.customer;

import com.zbank.customer.domain.DocumentType;
import com.zbank.customer.domain.EmploymentType;
import com.zbank.customer.dto.AddressRequest;
import com.zbank.customer.dto.CreditCardApplicationRequest;
import com.zbank.customer.dto.EmploymentDetailsRequest;
import com.zbank.customer.dto.IdentityDocumentRequest;
import com.zbank.customer.dto.PersonalDetailsRequest;

import java.math.BigDecimal;
import java.time.LocalDate;

public final class TestData {

    private TestData() {
    }

    public static PersonalDetailsRequest personal() {
        return new PersonalDetailsRequest("John", "Doe", LocalDate.of(1990, 5, 20),
                "John.Doe@Example.com", "+919876543210", address());
    }

    public static AddressRequest address() {
        return new AddressRequest("221B Baker Street", "Marylebone", "London", "Greater London",
                "nw1 6xe", "United Kingdom");
    }

    public static EmploymentDetailsRequest employment() {
        return new EmploymentDetailsRequest(EmploymentType.SALARIED, "HCL Technologies", "Engineer",
                new BigDecimal("250000"), 1);
    }

    public static IdentityDocumentRequest passport(String number) {
        return new IdentityDocumentRequest(DocumentType.PASSPORT, number);
    }

    public static CreditCardApplicationRequest validRequest() {
        return new CreditCardApplicationRequest(personal(), employment(), passport("A1234567"));
    }

    public static CreditCardApplicationRequest requestWith(PersonalDetailsRequest personal,
                                                           EmploymentDetailsRequest employment,
                                                           IdentityDocumentRequest document) {
        return new CreditCardApplicationRequest(personal, employment, document);
    }
}
