package com.zbank.customer.service;

import com.zbank.customer.TestData;
import com.zbank.customer.domain.ApplicationStatus;
import com.zbank.customer.domain.CreditCardApplication;
import com.zbank.customer.domain.Customer;
import com.zbank.customer.domain.DocumentType;
import com.zbank.customer.dto.ApplicationResponse;
import com.zbank.customer.dto.PersonalDetailsRequest;
import com.zbank.customer.config.KafkaTopicsProperties;
import com.zbank.customer.event.ApplicationSubmittedEvent;
import com.zbank.customer.outbox.OutboxWriter;
import com.zbank.customer.exception.BusinessValidationException;
import com.zbank.customer.exception.DuplicateApplicationException;
import com.zbank.customer.exception.ResourceNotFoundException;
import com.zbank.customer.mapper.CustomerMapper;
import com.zbank.customer.repository.CreditCardApplicationRepository;
import com.zbank.customer.repository.CustomerRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CustomerApplicationServiceTest {

    @Mock
    private CustomerRepository customerRepository;
    @Mock
    private CreditCardApplicationRepository applicationRepository;
    @Mock
    private ApplicationEligibilityValidator eligibilityValidator;
    @Mock
    private OutboxWriter outboxWriter;

    private CustomerApplicationService service;

    @BeforeEach
    void setUp() {
        var topics = new KafkaTopicsProperties("zbank.customer.application-submitted", 3, (short) 1);
        service = new CustomerApplicationService(customerRepository, applicationRepository, eligibilityValidator,
                outboxWriter, topics);
    }

    @Test
    void newCustomerApplicationIsSavedAndEventRaised() {
        when(customerRepository.findByIdentityDocumentDocumentTypeAndIdentityDocumentDocumentNumber(
                DocumentType.PASSPORT, "A1234567")).thenReturn(Optional.empty());
        when(customerRepository.save(any(Customer.class))).thenAnswer(inv -> withId(inv.getArgument(0), 1L));
        when(applicationRepository.save(any(CreditCardApplication.class))).thenAnswer(inv -> withId(inv.getArgument(0), 100L));

        ApplicationResponse response = service.submitApplication(TestData.validRequest());

        assertThat(response.status()).isEqualTo(ApplicationStatus.SUBMITTED);
        assertThat(response.applicationId()).isEqualTo(100L);
        assertThat(response.customerId()).isEqualTo(1L);

        // Event stored in the outbox (same transaction), keyed by application id
        ArgumentCaptor<Object> event = ArgumentCaptor.forClass(Object.class);
        ArgumentCaptor<UUID> eventId = ArgumentCaptor.forClass(UUID.class);
        verify(outboxWriter).write(eq("zbank.customer.application-submitted"), eq("100"), eventId.capture(),
                event.capture());
        assertThat(event.getValue()).isInstanceOf(ApplicationSubmittedEvent.class);
        ApplicationSubmittedEvent submitted = (ApplicationSubmittedEvent) event.getValue();
        assertThat(submitted.eventId()).isEqualTo(eventId.getValue());
        assertThat(submitted.applicationId()).isEqualTo(response.applicationId());
        assertThat(submitted.annualSalary()).isEqualByComparingTo("250000");
        assertThat(submitted.existingCreditCards()).isEqualTo(1);
        assertThat(submitted.documentNumber()).isEqualTo("A1234567");
    }

    @Test
    void documentNumberIsNormalisedBeforeLookup() {
        var request = TestData.requestWith(TestData.personal(), TestData.employment(), TestData.passport(" a1234567 "));
        when(customerRepository.findByIdentityDocumentDocumentTypeAndIdentityDocumentDocumentNumber(
                DocumentType.PASSPORT, "A1234567")).thenReturn(Optional.empty());
        when(customerRepository.save(any(Customer.class))).thenAnswer(inv -> withId(inv.getArgument(0), 1L));
        when(applicationRepository.save(any(CreditCardApplication.class))).thenAnswer(inv -> withId(inv.getArgument(0), 100L));

        service.submitApplication(request);

        ArgumentCaptor<Customer> customer = ArgumentCaptor.forClass(Customer.class);
        verify(customerRepository).save(customer.capture());
        assertThat(customer.getValue().getIdentityDocument().getDocumentNumber()).isEqualTo("A1234567");
        assertThat(customer.getValue().getEmail()).isEqualTo("john.doe@example.com");
        assertThat(customer.getValue().getAddress().getPostalCode()).isEqualTo("NW1 6XE");
        assertThat(customer.getValue().getEmployment().getEmployerName()).isEqualTo("HCL Technologies");
    }

    @Test
    void sameCustomerApplyingAgainIsDuplicate() {
        Customer existing = CustomerMapper.toCustomer(TestData.validRequest());
        when(customerRepository.findByIdentityDocumentDocumentTypeAndIdentityDocumentDocumentNumber(
                DocumentType.PASSPORT, "A1234567")).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> service.submitApplication(TestData.validRequest()))
                .isInstanceOf(DuplicateApplicationException.class);
        verify(customerRepository, never()).save(any());
        verify(applicationRepository, never()).save(any());
        verify(outboxWriter, never()).write(any(), any(), any(), any());
    }

    @Test
    void documentOwnedBySomeoneElseIsRejected() {
        Customer existing = CustomerMapper.toCustomer(TestData.validRequest());
        when(customerRepository.findByIdentityDocumentDocumentTypeAndIdentityDocumentDocumentNumber(
                DocumentType.PASSPORT, "A1234567")).thenReturn(Optional.of(existing));
        PersonalDetailsRequest p = TestData.personal();
        var impostor = TestData.requestWith(
                new PersonalDetailsRequest("Jane", p.lastName(), p.dateOfBirth(), p.email(), p.mobileNumber(), p.address()),
                TestData.employment(), TestData.passport("A1234567"));

        assertThatThrownBy(() -> service.submitApplication(impostor))
                .isInstanceOf(BusinessValidationException.class)
                .extracting("code").isEqualTo("IDENTITY_MISMATCH");
    }

    @Test
    void businessValidationFailureStopsProcessing() {
        org.mockito.Mockito.doThrow(new BusinessValidationException("APPLICANT_UNDERAGE", "too young"))
                .when(eligibilityValidator).validate(any());

        assertThatThrownBy(() -> service.submitApplication(TestData.validRequest()))
                .isInstanceOf(BusinessValidationException.class);
        verify(customerRepository, never()).save(any());
    }

    @Test
    void customerDetailsAreReturnedWithMaskedDocument() {
        Customer customer = withId(CustomerMapper.toCustomer(TestData.validRequest()), 1L);
        when(customerRepository.findById(customer.getId())).thenReturn(Optional.of(customer));

        var response = service.getCustomer(customer.getId());

        assertThat(response.customerId()).isEqualTo(customer.getId());
        assertThat(response.firstName()).isEqualTo("John");
        assertThat(response.address().city()).isEqualTo("London");
        assertThat(response.address().postalCode()).isEqualTo("NW1 6XE");
        assertThat(response.employerName()).isEqualTo("HCL Technologies");
        assertThat(response.annualSalary()).isEqualByComparingTo("250000");
        assertThat(response.maskedDocumentNumber()).isEqualTo("****4567");
    }

    @Test
    void unknownCustomerIsNotFound() {
        Long id = 999L;
        when(customerRepository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getCustomer(id)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void unknownApplicationIsNotFound() {
        Long id = 999L;
        when(applicationRepository.findWithCustomerById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getApplication(id)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void addressIsLinkedToCustomer() {
        Customer customer = CustomerMapper.toCustomer(TestData.validRequest());

        assertThat(customer.getAddress().getCustomer()).isSameAs(customer);
        assertThat(customer.getAddress().getAddressLine1()).isEqualTo("221B Baker Street");
    }

    /** Simulates the database assigning the sequence value on save. */
    private static <T> T withId(T entity, Long id) {
        ReflectionTestUtils.setField(entity, "id", id);
        return entity;
    }
}
