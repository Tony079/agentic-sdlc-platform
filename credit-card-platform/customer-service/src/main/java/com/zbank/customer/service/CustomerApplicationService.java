package com.zbank.customer.service;

import com.zbank.customer.domain.ApplicationStatus;
import com.zbank.customer.domain.CreditCardApplication;
import com.zbank.customer.domain.Customer;
import com.zbank.customer.dto.ApplicationResponse;
import com.zbank.customer.dto.CreditCardApplicationRequest;
import com.zbank.customer.dto.CustomerResponse;
import com.zbank.customer.dto.PersonalDetailsRequest;
import com.zbank.customer.exception.BusinessValidationException;
import com.zbank.customer.exception.DuplicateApplicationException;
import com.zbank.customer.exception.ResourceNotFoundException;
import com.zbank.customer.mapper.CustomerMapper;
import com.zbank.customer.repository.CreditCardApplicationRepository;
import com.zbank.customer.repository.CustomerRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/**
 * Use case: "As a new customer, I should be able to apply for a credit card with the Z Bank".
 * On valid information the application is stored and an event is raised that triggers the
 * customer credit rating check.
 */
@Service
public class CustomerApplicationService {

    private static final Logger log = LoggerFactory.getLogger(CustomerApplicationService.class);

    private final CustomerRepository customerRepository;
    private final CreditCardApplicationRepository applicationRepository;
    private final ApplicationEligibilityValidator eligibilityValidator;
    private final ApplicationEventPublisher eventPublisher;

    public CustomerApplicationService(CustomerRepository customerRepository,
                                      CreditCardApplicationRepository applicationRepository,
                                      ApplicationEligibilityValidator eligibilityValidator,
                                      ApplicationEventPublisher eventPublisher) {
        this.customerRepository = customerRepository;
        this.applicationRepository = applicationRepository;
        this.eligibilityValidator = eligibilityValidator;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public ApplicationResponse submitApplication(CreditCardApplicationRequest request) {
        eligibilityValidator.validate(request);

        Customer customer = customerRepository
                .findByIdentityDocumentDocumentTypeAndIdentityDocumentDocumentNumber(
                        request.identityDocument().documentType(),
                        CustomerMapper.normaliseDocumentNumber(request.identityDocument().documentNumber()))
                .map(existing -> prepareExistingCustomer(existing, request))
                .orElseGet(() -> customerRepository.save(CustomerMapper.toCustomer(request)));

        CreditCardApplication application = applicationRepository.save(new CreditCardApplication(customer));
        log.info("Credit card application {} submitted for customer {}", application.getId(), customer.getId());

        // Published to Kafka only after the transaction commits (see ApplicationEventRelay).
        eventPublisher.publishEvent(CustomerMapper.toSubmittedEvent(application));
        return CustomerMapper.toResponse(application);
    }

    @Transactional(readOnly = true)
    public ApplicationResponse getApplication(UUID applicationId) {
        return applicationRepository.findWithCustomerById(applicationId)
                .map(CustomerMapper::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Application", applicationId));
    }

    @Transactional(readOnly = true)
    public CustomerResponse getCustomer(UUID customerId) {
        return customerRepository.findById(customerId)
                .map(CustomerMapper::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Customer", customerId));
    }

    @Transactional(readOnly = true)
    public List<ApplicationResponse> getCustomerApplications(UUID customerId) {
        if (!customerRepository.existsById(customerId)) {
            throw new ResourceNotFoundException("Customer", customerId);
        }
        return applicationRepository.findByCustomerIdOrderBySubmittedAtDesc(customerId).stream()
                .map(CustomerMapper::toResponse)
                .toList();
    }

    /**
     * A returning customer (same identity document) may re-apply only when no application is
     * active, and only if the personal details match the document owner on record.
     */
    private Customer prepareExistingCustomer(Customer existing, CreditCardApplicationRequest request) {
        PersonalDetailsRequest personal = request.personalDetails();
        boolean sameOwner = existing.getFirstName().equalsIgnoreCase(personal.firstName().trim())
                && existing.getLastName().equalsIgnoreCase(personal.lastName().trim())
                && existing.getDateOfBirth().equals(personal.dateOfBirth());
        if (!sameOwner) {
            throw new BusinessValidationException("IDENTITY_MISMATCH",
                    "Personal details do not match the records held for this identity document");
        }
        if (applicationRepository.existsByCustomerIdAndStatusIn(existing.getId(), ApplicationStatus.activeStatuses())) {
            throw new DuplicateApplicationException(existing.getId());
        }
        existing.refreshProfile(
                CustomerMapper.normaliseEmail(personal.email()),
                personal.mobileNumber().trim(),
                personal.address().trim(),
                CustomerMapper.toEmployment(request.employmentDetails()));
        return existing;
    }
}
