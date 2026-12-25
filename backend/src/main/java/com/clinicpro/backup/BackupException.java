package com.clinicpro.backup;

/**
 * A backup-domain failure carrying the machine error code the API returns
 * (PASSWORD_TOO_SHORT, DECRYPT_FAILED, INVALID_ARCHIVE, RESTORE_ALREADY_PENDING,
 * BACKUP_FAILED…). The controller maps it to 400 — or 409 for
 * RESTORE_ALREADY_PENDING — so no backup error ever surfaces as a bare 500.
 */
public class BackupException extends RuntimeException {

    private final String code;

    public BackupException(String code, String message) {
        super(message);
        this.code = code;
    }

    public BackupException(String code, String message, Throwable cause) {
        super(message, cause);
        this.code = code;
    }

    public String getCode() {
        return code;
    }
}
