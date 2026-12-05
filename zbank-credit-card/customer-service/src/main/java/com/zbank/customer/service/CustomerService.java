package com.zbank.customer.service;

import com.zbank.customer.api.dto.CreateCustomerRequest;
import com.zbank.customer.api.dto.CustomerResponse;
import com.zbank.customer.domain.Customer;
import com.zbank.customer.exception.BusinessValidationException;
import com.zbank.customer.exception.CustomerNotFoundException;
import com.zbank.customer.exception.DuplicateCustomerException;
import com.zbank.customer.repository.CustomerRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.Period;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;

@Service
public class CustomerService {

    static final int MINIMUM_AGE = 18;

    private static final Logger log = LoggerFactory.getLogger(CustomerService.class);

    private final CustomerRepository repository;
    private final CustomerMapper mapper;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;

    public CustomerService(CustomerRepository repository,
                           CustomerMapper mapper,
                           ApplicationEventPublisher eventPublisher,
                           Clock clock) {
        this.repository = repository;
        this.mapper = mapper;
        this.eventPublisher = eventPublisher;
        this.clock = clock;
    }

    /**
     * Validates and stores a new credit card applicant. The {@code CustomerCreated} Kafka event is
     * published only after the transaction commits (see {@code CustomerEventPublisher}).
     */
    @Transactional
    public CustomerResponse createCustomer(CreateCustomerRequest request) {
        validateBusinessRules(request);

        Customer saved = repository.save(mapper.toNewCustomer(request));
        eventPublisher.publishEvent(mapper.toCreatedEvent(saved));

        log.info("Customer {} created with status {}", saved.getId(), saved.getStatus());
        return mapper.toResponse(saved);
    }

    @Transactional(readOnly = true)
    public CustomerResponse getCustomer(UUID customerId) {
        return repository.findById(customerId)
                .map(mapper::toResponse)
                .orElseThrow(() -> new CustomerNotFoundException(customerId));
    }

    private void validateBusinessRules(CreateCustomerRequest request) {
        List<Function<CreateCustomerRequest, Optional<String>>> ageAndEmploymentRules = List.of(
                this::applicantMustBeAdult,
                CustomerService::salariedApplicantNeedsEmployer);

        List<String> violations = ageAndEmploymentRules.stream()
                .map(rule -> rule.apply(request))
                .flatMap(Optional::stream)
                .toList();
        if (!violations.isEmpty()) {
            throw new BusinessValidationException(violations);
        }

        if (repository.existsByEmailIgnoreCase(CustomerMapper.normaliseEmail(request.personalDetails().email()))) {
            throw new DuplicateCustomerException("A customer with this email already exists");
        }
        var document = request.identityDocument();
        if (repository.existsByDocumentTypeAndDocumentNumber(
                document.documentType(), CustomerMapper.normaliseDocumentNumber(document.documentNumber()))) {
            throw new DuplicateCustomerException("A customer with this identity document already exists");
        }
    }

    private Optional<String> applicantMustBeAdult(CreateCustomerRequest request) {
        int age = Period.between(request.personalDetails().dateOfBirth(), LocalDate.now(clock)).getYears();
        return age >= MINIMUM_AGE
                ? Optional.empty()
                : Optional.of("Applicant must be at least " + MINIMUM_AGE + " years old");
    }

    private static Optional<String> salariedApplicantNeedsEmployer(CreateCustomerRequest request) {
        var employment = request.employmentDetails();
        boolean needsEmployer = switch (employment.employmentType()) {
            case SALARIED, SELF_EMPLOYED -> true;
            case UNEMPLOYED, RETIRED, STUDENT -> false;
        };
        boolean hasEmployer = Optional.ofNullable(employment.employerName()).filter(s -> !s.isBlank()).isPresent();
        return needsEmployer && !hasEmployer
                ? Optional.of("Employer name is required for " + employment.employmentType() + " applicants")
                : Optional.empty();
    }
}
