package com.clinicpro.booking;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * A Booking & Comms rule violation (Phase 3, Item C1), carried from the
 * booking service to the controller, which renders it as
 * {error: code, ...details} with the HTTP status kept here. Mirrors
 * CashException / DentalException so the API error style stays uniform.
 */
public class BookingException extends RuntimeException {

    private final int status;
    private final String code;
    private final Map<String, Object> details = new LinkedHashMap<>();

    public BookingException(int status, String code) {
        super(code);
        this.status = status;
        this.code = code;
    }

    public BookingException with(String key, Object value) {
        details.put(key, value);
        return this;
    }

    public int getStatus() {
        return status;
    }

    public String getCode() {
        return code;
    }

    public Map<String, Object> body() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("error", code);
        body.putAll(details);
        return body;
    }
}
