package com.zbank.customer.service;

import com.zbank.customer.domain.CreditCardApplication;
import com.zbank.customer.domain.Customer;
import com.zbank.customer.dto.ApplicationResponse;
import com.zbank.customer.dto.CreditCardApplicationRequest;
import com.zbank.customer.dto.CustomerResponse;
import com.zbank.customer.dto.PersonalDetailsRequest;
import com.zbank.customer.exception.BusinessValidationException;
import com.zbank.customer.exception.DuplicateApplicationException;
import com.zbank.customer.exception.ResourceNotFoundException;
import com.zbank.customer.config.KafkaTopicsProperties;
import com.zbank.customer.event.ApplicationSubmittedEvent;
import com.zbank.customer.mapper.CustomerMapper;
import com.zbank.customer.outbox.OutboxWriter;
import com.zbank.customer.repository.CreditCardApplicationRepository;
import com.zbank.customer.repository.CustomerRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;


/**
 * Use case: "As a new customer, I should be able to apply for a credit card with the Z Bank".
 * Captures basic, employment and identity details. On valid information the customer and the
 * application are stored together with an application-submitted event in the outbox; the
 * event is then published to Kafka so the credit rating check can start (Credit Rating Service).
 */
@Service
public class CustomerApplicationService {

    private static final Logger log = LoggerFactory.getLogger(CustomerApplicationService.class);

    private final CustomerRepository customerRepository;
    private final CreditCardApplicationRepository applicationRepository;
    private final ApplicationEligibilityValidator eligibilityValidator;
    private final OutboxWriter outboxWriter;
    private final KafkaTopicsProperties topics;

    public CustomerApplicationService(CustomerRepository customerRepository,
                                      CreditCardApplicationRepository applicationRepository,
                                      ApplicationEligibilityValidator eligibilityValidator,
                                      OutboxWriter outboxWriter,
                                      KafkaTopicsProperties topics) {
        this.customerRepository = customerRepository;
        this.applicationRepository = applicationRepository;
        this.eligibilityValidator = eligibilityValidator;
        this.outboxWriter = outboxWriter;
        this.topics = topics;
    }

    @Transactional
    public ApplicationResponse submitApplication(CreditCardApplicationRequest request) {
        eligibilityValidator.validate(request);

        customerRepository
                .findByIdentityDocumentDocumentTypeAndIdentityDocumentDocumentNumber(
                        request.identityDocument().documentType(),
                        CustomerMapper.normaliseDocumentNumber(request.identityDocument().documentNumber()))
                .ifPresent(existing -> rejectExistingDocument(existing, request.personalDetails()));

        Customer customer = customerRepository.save(CustomerMapper.toCustomer(request));
        CreditCardApplication application = applicationRepository.save(new CreditCardApplication(customer));
        log.info("Credit card application {} submitted for customer {}", application.getId(), customer.getId());

        // Transactional outbox: the event is stored in the same transaction as the customer and the
        // application, and OutboxPublisher sends it to Kafka. Data and event can never get out of sync.
        ApplicationSubmittedEvent event = CustomerMapper.toSubmittedEvent(application);
        outboxWriter.write(topics.applicationSubmitted(), application.getId().toString(), event.eventId(), event);
        return CustomerMapper.toResponse(application);
    }

    @Transactional(readOnly = true)
    public ApplicationResponse getApplication(Long applicationId) {
        return applicationRepository.findWithCustomerById(applicationId)
                .map(CustomerMapper::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Application", applicationId));
    }

    @Transactional(readOnly = true)
    public CustomerResponse getCustomer(Long customerId) {
        return customerRepository.findById(customerId)
                .map(CustomerMapper::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Customer", customerId));
    }

    /**
     * The identity document identifies the customer. If it is already on record, the same person
     * applying again is a duplicate (409); a different person using that document is rejected (422).
     */
    private static void rejectExistingDocument(Customer existing, PersonalDetailsRequest personal) {
        boolean sameOwner = existing.getFirstName().equalsIgnoreCase(personal.firstName().trim())
                && existing.getLastName().equalsIgnoreCase(personal.lastName().trim())
                && existing.getDateOfBirth().equals(personal.dateOfBirth());
        if (!sameOwner) {
            throw new BusinessValidationException("IDENTITY_MISMATCH",
                    "Personal details do not match the records held for this identity document");
        }
        throw new DuplicateApplicationException(existing.getId());
    }
}
