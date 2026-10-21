package com.compadres.users.dto;

import java.util.stream.Collectors;
import java.util.stream.Stream;

import lombok.Builder;

@Builder
public record AddressResponse(
        String addressId,
        String street,
        String number,
        String interiorNumber,
        String neighborhood,
        String city,
        String state,
        String country,
        String zipCode,
        String formattedAddress
) {

    /**
     * Reemplaza en Java la lógica de formato de fn_get_address(p_address_id, p_user_id)
     */
    public static String formatAddress(
            String street,
            String number,
            String interiorNumber,
            String neighborhood,
            String city,
            String state,
            String country,
            String zipCode) {

        StringBuilder streetLine = new StringBuilder();
        if (street != null && !street.isBlank()) {
            streetLine.append(street.trim());
        }
        if (number != null && !number.isBlank()) {
            if (!streetLine.isEmpty()) {
                streetLine.append(" ");
            }
            streetLine.append(number.trim());
        }
        if (interiorNumber != null && !interiorNumber.isBlank()) {
            streetLine.append(" Int. ").append(interiorNumber.trim());
        }

        return Stream.of(
                        streetLine.toString(),
                        neighborhood,
                        city,
                        state,
                        country,
                        zipCode)
                .filter(part -> part != null && !part.isBlank())
                .map(String::trim)
                .collect(Collectors.joining(", "));
    }
}
