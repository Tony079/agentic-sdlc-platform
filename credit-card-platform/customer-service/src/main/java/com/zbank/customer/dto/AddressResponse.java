package com.zbank.customer.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record AddressResponse(
        String addressLine1,
        String addressLine2,
        String city,
        String state,
        String postalCode,
        String country) {
}
