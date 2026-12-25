package com.clinicpro.backup;

import javax.crypto.AEADBadTagException;
import javax.crypto.Cipher;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.security.spec.KeySpec;

/**
 * The encrypted export format (Item 8, architecture §1: «النسخ الاحتياطية
 * المصدّرة تُشفَّر AES-256-GCM بكلمة سر يختارها الطبيب» — Law 18-07: health
 * data leaving the clinic folder must be encrypted).
 *
 * Layout:  "CLINICBAK1" (10 ASCII bytes) | salt (16) | IV (12) | AES-256-GCM
 * ciphertext+tag. Key = PBKDF2WithHmacSHA256(password, salt, 120 000
 * iterations, 256 bit). A fresh random salt and IV per export, so two
 * exports of the same data never produce the same bytes.
 *
 * A wrong password and a corrupted archive are INDISTINGUISHABLE by design
 * (GCM tag verification fails either way) — both surface as DECRYPT_FAILED.
 * Losing the password means losing the backup; there is no recovery path,
 * and the UI says so before export.
 */
public final class BackupCrypto {

    public static final byte[] MAGIC = "CLINICBAK1".getBytes(StandardCharsets.US_ASCII);
    static final int SALT_BYTES = 16;
    static final int IV_BYTES = 12;
    static final int PBKDF2_ITERATIONS = 120_000;
    static final int KEY_BITS = 256;
    static final int GCM_TAG_BITS = 128;

    private BackupCrypto() {
    }

    private static SecretKeySpec deriveKey(String password, byte[] salt) throws Exception {
        KeySpec spec = new PBEKeySpec(password.toCharArray(), salt, PBKDF2_ITERATIONS, KEY_BITS);
        byte[] key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                .generateSecret(spec).getEncoded();
        return new SecretKeySpec(key, "AES");
    }

    /** Encrypts the plain backup zip into the CLINICBAK1 envelope. */
    public static byte[] encrypt(String password, byte[] plainZip) {
        try {
            SecureRandom random = new SecureRandom();
            byte[] salt = new byte[SALT_BYTES];
            byte[] iv = new byte[IV_BYTES];
            random.nextBytes(salt);
            random.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, deriveKey(password, salt),
                    new GCMParameterSpec(GCM_TAG_BITS, iv));
            byte[] ciphertext = cipher.doFinal(plainZip);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            out.write(MAGIC);
            out.write(salt);
            out.write(iv);
            out.write(ciphertext);
            return out.toByteArray();
        } catch (Exception e) {
            throw new BackupException("BACKUP_FAILED", "Encryption failed", e);
        }
    }

    /**
     * Decrypts a CLINICBAK1 envelope back to the plain backup zip.
     *
     * @throws BackupException INVALID_ARCHIVE when the magic is missing,
     *                         DECRYPT_FAILED when the password is wrong or
     *                         the bytes were tampered with.
     */
    public static byte[] decrypt(String password, byte[] envelope) {
        if (envelope == null || envelope.length < MAGIC.length + SALT_BYTES + IV_BYTES + 16) {
            throw new BackupException("INVALID_ARCHIVE", "Not a ClinicPro encrypted backup");
        }
        for (int i = 0; i < MAGIC.length; i++) {
            if (envelope[i] != MAGIC[i]) {
                throw new BackupException("INVALID_ARCHIVE", "Not a ClinicPro encrypted backup");
            }
        }
        byte[] salt = new byte[SALT_BYTES];
        byte[] iv = new byte[IV_BYTES];
        System.arraycopy(envelope, MAGIC.length, salt, 0, SALT_BYTES);
        System.arraycopy(envelope, MAGIC.length + SALT_BYTES, iv, 0, IV_BYTES);
        int cipherOffset = MAGIC.length + SALT_BYTES + IV_BYTES;
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, deriveKey(password, salt),
                    new GCMParameterSpec(GCM_TAG_BITS, iv));
            return cipher.doFinal(envelope, cipherOffset, envelope.length - cipherOffset);
        } catch (AEADBadTagException e) {
            throw new BackupException("DECRYPT_FAILED", "Wrong password or corrupted archive", e);
        } catch (Exception e) {
            throw new BackupException("DECRYPT_FAILED", "Wrong password or corrupted archive", e);
        }
    }
}
