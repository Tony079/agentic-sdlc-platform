package com.zbank.application.client;

import com.zbank.application.common.web.BusinessException;
import com.zbank.application.common.web.CorrelationIdFilter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Duration;
import java.util.Optional;

@Component
@ConditionalOnProperty(name = "clients.credit-rating.mode", havingValue = "rest", matchIfMissing = true)
public class RestCreditRatingClient implements CreditRatingClient {

    private static final Logger log = LoggerFactory.getLogger(RestCreditRatingClient.class);

    private final RestClient restClient;

    public RestCreditRatingClient(RestClient.Builder builder,
                                  @Value("${clients.credit-rating.base-url}") String baseUrl,
                                  @Value("${clients.credit-rating.connect-timeout:2s}") Duration connectTimeout,
                                  @Value("${clients.credit-rating.read-timeout:5s}") Duration readTimeout) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(connectTimeout);
        factory.setReadTimeout(readTimeout);
        this.restClient = builder.baseUrl(baseUrl).requestFactory(factory).build();
    }

    @Override
    public CreditScoreResult evaluate(CreditScoreRequest request) {
        try {
            return Optional.ofNullable(restClient.post()
                            .uri("/api/v1/credit-scores/evaluate")
                            .header(CorrelationIdFilter.HEADER, CorrelationIdFilter.current())
                            .body(request)
                            .retrieve()
                            .onStatus(status -> status.is4xxClientError(), (req, res) -> {
                                throw new BusinessException(HttpStatus.BAD_GATEWAY, "CREDIT_RATING_REJECTED",
                                        "Credit rating rejected the request (" + res.getStatusCode().value() + ")");
                            })
                            .body(CreditScoreResult.class))
                    .orElseThrow(() -> unavailable(null));
        } catch (BusinessException e) {
            throw e;
        } catch (RestClientException e) {
            throw unavailable(e);
        }
    }

    private static BusinessException unavailable(Exception cause) {
        log.warn("Credit rating service unavailable: {}", cause == null ? "empty response" : cause.getMessage());
        return new BusinessException(HttpStatus.SERVICE_UNAVAILABLE, "CREDIT_RATING_UNAVAILABLE",
                "Credit rating is temporarily unavailable, please retry");
    }
}
