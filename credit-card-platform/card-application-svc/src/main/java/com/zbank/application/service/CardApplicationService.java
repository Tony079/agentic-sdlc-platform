package com.zbank.application.service;

import com.zbank.application.api.dto.ApplicationResponse;
import com.zbank.application.api.dto.CardApplicationRequest;
import com.zbank.application.api.dto.EmploymentDetails;
import com.zbank.application.api.dto.IdentityDocumentDetails;
import com.zbank.application.api.dto.PersonalDetails;
import com.zbank.application.client.CreditRatingClient;
import com.zbank.application.client.CreditScoreRequest;
import com.zbank.application.client.CreditScoreResult;
import com.zbank.application.common.messaging.OutboxService;
import com.zbank.application.common.security.CryptoService;
import com.zbank.application.common.security.HashingService;
import com.zbank.application.common.web.BusinessException;
import com.zbank.application.domain.ApplicationStatus;
import com.zbank.application.domain.CardApplication;
import com.zbank.application.domain.CardApplicationRepository;
import com.zbank.application.domain.Customer;
import com.zbank.application.domain.CustomerRepository;
import com.zbank.application.domain.EmploymentDetail;
import com.zbank.application.domain.EmploymentDetailRepository;
import com.zbank.application.domain.IdentityDocument;
import com.zbank.application.domain.IdentityDocumentRepository;
import com.zbank.application.messaging.Topics;
import com.zbank.application.messaging.events.ApplicationDecidedEvent;
import com.zbank.application.messaging.events.ApplicationScoredEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.UUID;

@Service
public class CardApplicationService {

    private static final Logger log = LoggerFactory.getLogger(CardApplicationService.class);

    private final CustomerRepository customerRepository;
    private final EmploymentDetailRepository employmentRepository;
    private final IdentityDocumentRepository documentRepository;
    private final CardApplicationRepository applicationRepository;
    private final CreditRatingClient creditRatingClient;
    private final OutboxService outboxService;
    private final HashingService hashingService;
    private final CryptoService cryptoService;

    public CardApplicationService(CustomerRepository customerRepository,
                                  EmploymentDetailRepository employmentRepository,
                                  IdentityDocumentRepository documentRepository,
                                  CardApplicationRepository applicationRepository,
                                  CreditRatingClient creditRatingClient,
                                  OutboxService outboxService,
                                  HashingService hashingService,
                                  CryptoService cryptoService) {
        this.customerRepository = customerRepository;
        this.employmentRepository = employmentRepository;
        this.documentRepository = documentRepository;
        this.applicationRepository = applicationRepository;
        this.creditRatingClient = creditRatingClient;
        this.outboxService = outboxService;
        this.hashingService = hashingService;
        this.cryptoService = cryptoService;
    }

    /**
     * Saves the application, gets the credit score from credit-rating-svc and queues ApplicationScored.
     * One transaction: if scoring fails nothing is saved and the client can simply retry.
     */
    @Transactional
    public ApplicationResponse apply(CardApplicationRequest request) {
        IdentityDocumentDetails doc = request.identityDocument();
        String documentHash = hashingService.hashDocumentNumber(doc.documentNumber());
        String email = request.personal().email().trim().toLowerCase(Locale.ROOT);
        rejectDuplicates(doc, documentHash, email);

        Customer customer = customerRepository.save(toCustomer(request.personal(), email));
        EmploymentDetails employment = request.employment();
        employmentRepository.save(new EmploymentDetail(customer.getCustomerId(), employment.employmentType(),
                trimToNull(employment.employerName()), employment.annualSalary(), employment.existingCardsCount()));
        documentRepository.save(new IdentityDocument(customer.getCustomerId(), doc.documentType(),
                cryptoService.encrypt(doc.documentNumber().trim()), documentHash));
        CardApplication application = applicationRepository.save(new CardApplication(customer.getCustomerId()));

        CreditScoreResult score = creditRatingClient.evaluate(new CreditScoreRequest(
                application.getApplicationId(), customer.getCustomerId(), documentHash,
                employment.annualSalary(), employment.existingCardsCount()));
        application.markScored(score.score());

        outboxService.enqueue(Topics.APPLICATION_SCORED, application.getApplicationId().toString(),
                ApplicationScoredEvent.TYPE, new ApplicationScoredEvent(application.getApplicationId(),
                        customer.getCustomerId(), documentHash, score.score(), score.source()));
        log.info("Application {} scored {} ({})", application.getApplicationId(), score.score(), score.ruleApplied());
        return ApplicationResponse.from(application);
    }

    @Transactional(readOnly = true)
    public ApplicationResponse get(UUID applicationId) {
        return applicationRepository.findById(applicationId)
                .map(ApplicationResponse::from)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "APPLICATION_NOT_FOUND",
                        "Application " + applicationId + " not found"));
    }

    /** Applies the decision from card-issuance-svc. Repeated or late decisions are ignored. */
    @Transactional
    public void applyDecision(ApplicationDecidedEvent event) {
        CardApplication application = applicationRepository.findById(event.applicationId())
                .orElseThrow(() -> new IllegalArgumentException("Unknown application " + event.applicationId()));
        if (application.getStatus().isFinal()) {
            log.info("Application {} already decided ({}), ignoring", application.getApplicationId(),
                    application.getStatus());
            return;
        }
        ApplicationStatus decision = ApplicationStatus.valueOf(event.decision());
        application.decide(decision, event.cardType(), event.creditLimit(), event.maskedCardNumber(), event.reason());
        log.info("Application {} is now {}", application.getApplicationId(), decision);
    }

    private void rejectDuplicates(IdentityDocumentDetails doc, String documentHash, String email) {
        if (documentRepository.existsByDocumentTypeAndDocumentNumberHash(doc.documentType(), documentHash)) {
            throw new BusinessException(HttpStatus.CONFLICT, "DUPLICATE_APPLICATION",
                    "An application already exists for this identity document");
        }
        if (customerRepository.existsByEmail(email)) {
            throw new BusinessException(HttpStatus.CONFLICT, "EMAIL_ALREADY_REGISTERED",
                    "A customer with this email already exists");
        }
    }

    private static Customer toCustomer(PersonalDetails p, String email) {
        return new Customer(p.firstName().trim(), p.lastName().trim(), p.dateOfBirth(), email, p.mobile(),
                p.addressLine().trim(), p.city().trim(), p.country());
    }

    private static String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
