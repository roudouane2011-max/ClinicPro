package com.clinicpro.comms;

import com.clinicpro.booking.PublicBookingService;

/**
 * The ONE place phone numbers are normalized for messaging (Phase 3, Item
 * C2). The accepted-forms rule itself is Item C1's (local 0[567]XXXXXXXX,
 * +213 / 00213 / 213 forms), reused via PublicBookingService.normalizePhone
 * so the booking page and the senders can never drift apart. Messaging
 * dials the INTERNATIONAL digits form (213…), which is the local form with
 * the leading 0 replaced by the country code.
 */
public final class PhoneNumbers {

    private PhoneNumbers() {
    }

    /** Local 0-form, or null when the number is not an Algerian mobile. */
    public static String normalizeLocal(String raw) {
        return PublicBookingService.normalizePhone(raw);
    }

    /** International digits (213…), or null when invalid. */
    public static String toInternational(String raw) {
        String local = normalizeLocal(raw);
        return local == null ? null : "213" + local.substring(1);
    }
}
