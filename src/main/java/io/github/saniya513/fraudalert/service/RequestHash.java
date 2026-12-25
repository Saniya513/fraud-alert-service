package io.github.saniya513.fraudalert.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

import io.github.saniya513.fraudalert.rules.Transfer;

/**
 * A fingerprint of a transfer's details. A retry must carry the same details as the first try;
 * the same ID with a different amount or receiver is a bug or an attack, not a retry.
 */
public final class RequestHash {

    private RequestHash() { }

    public static String of(Transfer t) {
        String canonical = String.join("|",
                t.transferId().toString(),
                t.fromAccountId(),
                t.toAccountId(),
                t.senderUserId(),
                t.amount().stripTrailingZeros().toPlainString(),
                t.currency(),
                t.requestedAt().toString(),
                t.fromAccountOpenedAt().toString());
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(canonical.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is always available", e);
        }
    }
}
