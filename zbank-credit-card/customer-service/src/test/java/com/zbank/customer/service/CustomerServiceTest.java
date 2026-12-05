package com.zbank.customer.service;

import com.zbank.customer.TestData;
import com.zbank.customer.api.dto.CreateCustomerRequest;
import com.zbank.customer.domain.Customer;
import com.zbank.customer.domain.CustomerStatus;
import com.zbank.customer.domain.EmploymentType;
import com.zbank.customer.domain.IdentityDocumentType;
import com.zbank.customer.event.CustomerCreatedEvent;
import com.zbank.customer.exception.BusinessValidationException;
import com.zbank.customer.exception.CustomerNotFoundException;
import com.zbank.customer.exception.DuplicateCustomerException;
import com.zbank.customer.repository.CustomerRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CustomerServiceTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-05T10:00:00Z"), ZoneOffset.UTC);
    private static final UUID ID = UUID.fromString("11111111-1111-1111-1111-111111111111");

    @Mock
    private CustomerRepository repository;
    @Mock
    private ApplicationEventPublisher eventPublisher;

    private CustomerService service;

    @BeforeEach
    void setUp() {
        CustomerMapper mapper = new CustomerMapper(CLOCK, () -> ID);
        service = new CustomerService(repository, mapper, eventPublisher, CLOCK);
    }

    @Test
    void createsCustomerNormalisesDataAndPublishesEvent() {
        when(repository.save(any(Customer.class))).thenAnswer(inv -> inv.getArgument(0));

        var response = service.createCustomer(TestData.validRequest("  Jane.Doe@Example.com ", "ab1234567"));

        ArgumentCaptor<Customer> saved = ArgumentCaptor.forClass(Customer.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getEmail()).isEqualTo("jane.doe@example.com");
        assertThat(saved.getValue().getDocumentNumber()).isEqualTo("AB1234567");
        assertThat(saved.getValue().getStatus()).isEqualTo(CustomerStatus.APPLICATION_SUBMITTED);

        assertThat(response.customerId()).isEqualTo(ID);
        assertThat(response.fullName()).isEqualTo("Jane Doe");
        assertThat(response.maskedDocumentNumber()).isEqualTo("*****4567");

        ArgumentCaptor<CustomerCreatedEvent> event = ArgumentCaptor.forClass(CustomerCreatedEvent.class);
        verify(eventPublisher).publishEvent(event.capture());
        assertThat(event.getValue().customerId()).isEqualTo(ID);
        assertThat(event.getValue().eventType()).isEqualTo("CustomerCreated");
        assertThat(event.getValue().annualSalary()).isEqualByComparingTo(new BigDecimal("85000.00"));
        assertThat(event.getValue().existingCardsCount()).isEqualTo(1);
        assertThat(event.getValue().maskedDocumentNumber()).doesNotContain("AB123");
    }

    @Test
    void rejectsDuplicateEmail() {
        when(repository.existsByEmailIgnoreCase("jane.doe@example.com")).thenReturn(true);

        assertThatThrownBy(() -> service.createCustomer(TestData.validRequest()))
                .isInstanceOf(DuplicateCustomerException.class)
                .hasMessageContaining("email");
        verify(repository, never()).save(any());
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    void rejectsDuplicateIdentityDocument() {
        when(repository.existsByDocumentTypeAndDocumentNumber(IdentityDocumentType.PASSPORT, "AB1234567"))
                .thenReturn(true);

        assertThatThrownBy(() -> service.createCustomer(TestData.validRequest()))
                .isInstanceOf(DuplicateCustomerException.class)
                .hasMessageContaining("identity document");
        verify(repository, never()).save(any());
    }

    @Test
    void rejectsApplicantUnder18() {
        var request = new CreateCustomerRequest(
                TestData.personal(LocalDate.of(2009, 1, 1), "teen@example.com"),
                TestData.employment(EmploymentType.STUDENT, null),
                TestData.document("XY987654"));

        assertThatThrownBy(() -> service.createCustomer(request))
                .isInstanceOf(BusinessValidationException.class)
                .hasMessageContaining("at least 18");
        verify(repository, never()).save(any());
    }

    @Test
    void acceptsApplicantTurning18Today() {
        when(repository.save(any(Customer.class))).thenAnswer(inv -> inv.getArgument(0));
        var request = new CreateCustomerRequest(
                TestData.personal(LocalDate.of(2008, 12, 5), "adult@example.com"),
                TestData.employment(EmploymentType.STUDENT, null),
                TestData.document("XY987654"));

        assertThat(service.createCustomer(request).customerId()).isEqualTo(ID);
    }

    @Test
    void salariedApplicantMustProvideEmployer() {
        var request = new CreateCustomerRequest(
                TestData.personal(LocalDate.of(1990, 1, 1), "jane@example.com"),
                TestData.employment(EmploymentType.SALARIED, "  "),
                TestData.document("XY987654"));

        assertThatThrownBy(() -> service.createCustomer(request))
                .isInstanceOfSatisfying(BusinessValidationException.class,
                        ex -> assertThat(ex.getViolations()).containsExactly(
                                "Employer name is required for SALARIED applicants"));
    }

    @Test
    void reportsAllBusinessViolationsTogether() {
        var request = new CreateCustomerRequest(
                TestData.personal(LocalDate.of(2015, 1, 1), "kid@example.com"),
                TestData.employment(EmploymentType.SELF_EMPLOYED, null),
                TestData.document("XY987654"));

        assertThatThrownBy(() -> service.createCustomer(request))
                .isInstanceOfSatisfying(BusinessValidationException.class,
                        ex -> assertThat(ex.getViolations()).hasSize(2));
    }

    @Test
    void getCustomerThrowsWhenMissing() {
        when(repository.findById(ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getCustomer(ID)).isInstanceOf(CustomerNotFoundException.class);
    }
}
