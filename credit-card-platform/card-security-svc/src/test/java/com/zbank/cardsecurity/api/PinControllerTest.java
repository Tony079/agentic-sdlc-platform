package com.zbank.cardsecurity.api;

import com.zbank.cardsecurity.api.dto.PinChangeResponse;
import com.zbank.cardsecurity.service.PinService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import java.time.Instant;
import java.util.UUID;

import static org.hamcrest.Matchers.hasItem;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PinController.class)
class PinControllerTest {

    @Autowired
    MockMvc mvc;
    @MockitoBean
    PinService pinService;

    @Test
    void changesPin() throws Exception {
        given(pinService.changeFirstTimePin(any(), anyString())).willReturn(
                new PinChangeResponse(UUID.randomUUID(), "XXXX-XXXX-XXXX-1111", "PIN_GENERATED", Instant.now()));

        changePin("4111111111111111", "4826", "P1234567", "7391", "7391")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PIN_GENERATED"));
    }

    @Test
    void confirmationMustMatch() throws Exception {
        changePin("4111111111111111", "4826", "P1234567", "7391", "7392")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", hasItem("confirmNewPin")));
    }

    @Test
    void cardNumberMustPassLuhn() throws Exception {
        changePin("4111111111111112", "4826", "P1234567", "7391", "7391")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", hasItem("cardNumber")));
    }

    @Test
    void pinsMustBeFourDigits() throws Exception {
        changePin("4111111111111111", "48a6", "P1234567", "73911", "73911")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[*].field", hasItem("firstTimePin")))
                .andExpect(jsonPath("$.errors[*].field", hasItem("newPin")));
    }

    @Test
    void allFieldsRequired() throws Exception {
        mvc.perform(MockMvcRequestBuilders.post("/api/v1/cards/pin/change")
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.length()").value(5));
    }

    private ResultActions changePin(String card, String firstPin, String doc, String newPin, String confirm)
            throws Exception {
        return mvc.perform(MockMvcRequestBuilders.post("/api/v1/cards/pin/change")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"cardNumber":"%s","firstTimePin":"%s","documentNumber":"%s",
                         "newPin":"%s","confirmNewPin":"%s"}
                        """.formatted(card, firstPin, doc, newPin, confirm)));
    }
}
