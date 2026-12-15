package com.libra.dto;

import java.util.Map;

/**
 * Standard API error payload matching the Libra error contract.
 */
public record ErrorResponse(String code, String message, Map<String, String> fieldErrors) {
}
