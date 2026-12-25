package com.clinicpro.specialty;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * A specialty-sheets business rule violation (Phase 4, Item S1), carried
 * from SpecialtyService to the controller, which renders it as
 * {error: code, ...details} with the HTTP status kept here. Mirrors
 * DentalException's shape so the API error style stays uniform.
 */
public class SpecialtyException extends RuntimeException {

    private final int status;
    private final String code;
    private final Map<String, Object> details = new LinkedHashMap<>();

    public SpecialtyException(int status, String code) {
        super(code);
        this.status = status;
        this.code = code;
    }

    public SpecialtyException with(String key, Object value) {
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
