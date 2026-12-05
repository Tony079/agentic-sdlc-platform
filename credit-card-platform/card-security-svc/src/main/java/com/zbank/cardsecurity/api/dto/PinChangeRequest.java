package com.zbank.cardsecurity.api.dto;

import com.zbank.cardsecurity.validation.PinsMatch;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import org.hibernate.validator.constraints.LuhnCheck;

/** First-time login: replace the generated PIN. toString() never prints secrets. */
@PinsMatch
public record PinChangeRequest(
        @NotBlank(message = "cardNumber is required")
        @Pattern(regexp = "^\\d{16}$", message = "cardNumber must be 16 digits")
        @LuhnCheck(message = "cardNumber is not a valid card number")
        String cardNumber,

        @NotBlank(message = "firstTimePin is required")
        @Pattern(regexp = "^\\d{4}$", message = "firstTimePin must be 4 digits")
        String firstTimePin,

        @NotBlank(message = "documentNumber is required")
        @Pattern(regexp = "^[A-Za-z0-9-]{5,20}$", message = "documentNumber must be 5-20 letters, digits or -")
        String documentNumber,

        @NotBlank(message = "newPin is required")
        @Pattern(regexp = "^\\d{4}$", message = "newPin must be 4 digits")
        String newPin,

        @NotBlank(message = "confirmNewPin is required")
        String confirmNewPin) {

    @Override
    public String toString() {
        String last4 = cardNumber != null && cardNumber.length() >= 4
                ? cardNumber.substring(cardNumber.length() - 4) : "????";
        return "PinChangeRequest[card=XXXX-XXXX-XXXX-" + last4 + ", secrets=***]";
    }
}
