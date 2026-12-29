package com.platform.user.common.id;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.UUID;

/**
 * Generates RFC 9562 UUIDv7 values: time-ordered 48-bit Unix epoch milliseconds
 * + version 7 + 74 bits of CSPRNG entropy. Ideal for PostgreSQL B-tree primary keys.
 */
public final class UuidV7Generator {

    private static final SecureRandom RANDOM = new SecureRandom();

    private UuidV7Generator() {
    }

    public static UUID generate() {
        long timestampMs = Instant.now().toEpochMilli();

        byte[] randomBytes = new byte[10];
        RANDOM.nextBytes(randomBytes);

        // Most significant 64 bits: 48-bit timestamp | 4-bit version (0b0111) | 12-bit rand_a
        long msb = (timestampMs << 16)
                | (0x7000L)
                | ((randomBytes[0] & 0x0FL) << 8)
                | (randomBytes[1] & 0xFFL);

        // Least significant 64 bits: 2-bit variant (0b10) | 62-bit rand_b
        long lsb = 0;
        for (int i = 2; i < 10; i++) {
            lsb = (lsb << 8) | (randomBytes[i] & 0xFFL);
        }
        lsb = (lsb & 0x3FFF_FFFF_FFFF_FFFFL) | 0x8000_0000_0000_0000L;

        return new UUID(msb, lsb);
    }
}
