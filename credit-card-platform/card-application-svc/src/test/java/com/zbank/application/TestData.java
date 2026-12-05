package com.zbank.application;

import com.zbank.application.api.dto.CardApplicationRequest;
import com.zbank.application.api.dto.EmploymentDetails;
import com.zbank.application.api.dto.IdentityDocumentDetails;
import com.zbank.application.api.dto.PersonalDetails;
import com.zbank.application.domain.DocumentType;
import com.zbank.application.domain.EmploymentType;

import java.math.BigDecimal;
import java.time.LocalDate;

public final class TestData {

    public static final String VALID_JSON = """
            {
              "personal": {
                "firstName": "Jane", "lastName": "Doe", "dateOfBirth": "1990-04-15",
                "email": "jane.doe@example.com", "mobile": "+14155550123",
                "addressLine": "1 Main Street", "city": "Springfield", "country": "US"
              },
              "employment": {
                "employmentType": "SALARIED", "employerName": "Acme Corp",
                "annualSalary": 250000, "existingCardsCount": 1
              },
              "identityDocument": { "documentType": "PASSPORT", "documentNumber": "P1234567" }
            }
            """;

    private TestData() {
    }

    public static CardApplicationRequest request(String email, String documentNumber, String salary, int cards) {
        return new CardApplicationRequest(
                new PersonalDetails("Jane", "Doe", LocalDate.of(1990, 4, 15), email, "+14155550123",
                        "1 Main Street", "Springfield", "US"),
                new EmploymentDetails(EmploymentType.SALARIED, "Acme Corp", new BigDecimal(salary), cards),
                new IdentityDocumentDetails(DocumentType.PASSPORT, documentNumber));
    }
}
