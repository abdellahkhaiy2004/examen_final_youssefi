package org.sid.beneficiaryservice.command.aggregates;

import java.math.BigInteger;

/** Test data: RIBs computed with the Moroccan key formula {@code 97 - ((first 22 digits * 100) mod 97)}. */
final class RibSamples {

    static final String VALID_RIB = withKey("0117800000123456789012");       // 011780000012345678901296
    static final String OTHER_VALID_RIB = withKey("1810100000098765432109"); // 181010000009876543210958
    static final String BAD_KEY_RIB = "011780000012345678901200";

    private RibSamples() {
    }

    /** Appends the 2-digit check key to a 22-digit RIB body. */
    static String withKey(String body22) {
        int key = 97 - new BigInteger(body22).multiply(BigInteger.valueOf(100)).mod(BigInteger.valueOf(97)).intValue();
        return body22 + String.format("%02d", key);
    }
}
