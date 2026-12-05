package com.zbank.application.api;

import com.zbank.application.TestData;
import com.zbank.application.api.dto.ApplicationResponse;
import com.zbank.application.common.web.BusinessException;
import com.zbank.application.domain.ApplicationStatus;
import com.zbank.application.service.CardApplicationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.UUID;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.endsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(CardApplicationController.class)
class CardApplicationControllerTest {

    @Autowired
    private MockMvc mvc;
    @MockitoBean
    private CardApplicationService service;

    @Test
    void createsApplication() throws Exception {
        UUID id = UUID.randomUUID();
        given(service.apply(any())).willReturn(new ApplicationResponse(id, UUID.randomUUID(),
                ApplicationStatus.SCORED, 500, null, null, null, null, Instant.now(), Instant.now()));

        mvc.perform(post("/api/v1/applications").contentType(MediaType.APPLICATION_JSON).content(TestData.VALID_JSON))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith("/api/v1/applications/" + id)))
                .andExpect(jsonPath("$.status").value("SCORED"))
                .andExpect(jsonPath("$.creditScore").value(500))
                .andExpect(jsonPath("$.cardType").doesNotExist());
    }

    @Test
    void rejectsMissingSections() throws Exception {
        mvc.perform(post("/api/v1/applications").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors.length()").value(3));
    }

    @Test
    void rejectsBadFieldFormats() throws Exception {
        String body = TestData.VALID_JSON
                .replace("\"jane.doe@example.com\"", "\"not-an-email\"")
                .replace("\"1990-04-15\"", "\"2015-01-01\"")
                .replace("\"P1234567\"", "\"P1\"")
                .replace("\"US\"", "\"usa\"");

        mvc.perform(post("/api/v1/applications").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", hasItem("personal.email")))
                .andExpect(jsonPath("$.errors[*].field", hasItem("personal.dateOfBirth")))
                .andExpect(jsonPath("$.errors[*].field", hasItem("personal.country")))
                .andExpect(jsonPath("$.errors[*].field", hasItem("identityDocument.documentNumber")));
    }

    @Test
    void requiresEmployerForSalaried() throws Exception {
        String body = TestData.VALID_JSON.replace("\"employerName\": \"Acme Corp\",", "");

        mvc.perform(post("/api/v1/applications").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", hasItem("employment.employerNameValid")));
    }

    @Test
    void rejectsUnknownEnumValue() throws Exception {
        String body = TestData.VALID_JSON.replace("\"PASSPORT\"", "\"LIBRARY_CARD\"");

        mvc.perform(post("/api/v1/applications").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("MALFORMED_REQUEST"));
    }

    @Test
    void returns404ForUnknownApplication() throws Exception {
        UUID id = UUID.randomUUID();
        given(service.get(id)).willThrow(new BusinessException(HttpStatus.NOT_FOUND, "APPLICATION_NOT_FOUND", "nope"));

        mvc.perform(get("/api/v1/applications/" + id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("APPLICATION_NOT_FOUND"))
                .andExpect(jsonPath("$.correlationId").exists());
    }

    @Test
    void returns400ForNonUuidId() throws Exception {
        mvc.perform(get("/api/v1/applications/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("MALFORMED_REQUEST"));
    }
}
