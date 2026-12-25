package com.clinicpro.cash;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * A cash-register business rule violation, carried from CashRegisterService
 * to the controllers, which render it as {error: code, ...details} with the
 * HTTP status kept here. Mirrors the error-body style of Items 1–5.
 */
public class CashException extends RuntimeException {

    private final int status;
    private final String code;
    private final Map<String, Object> details = new LinkedHashMap<>();

    public CashException(int status, String code) {
        super(code);
        this.status = status;
        this.code = code;
    }

    public CashException with(String key, Object value) {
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
