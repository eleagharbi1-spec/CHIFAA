package tn.chifaa.api.auth;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;
import tn.chifaa.api.config.ChifaaProperties;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OtpServiceTest {

    private static final String PHONE = "+21690000000";

    /** Horloge réglable à la main. */
    private static final class TestClock extends Clock {
        Instant now = Instant.parse("2026-01-01T10:00:00Z");

        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    private final TestClock clock = new TestClock();
    private final OtpService otp = new OtpService(
            new ChifaaProperties.Otp(Duration.ofMinutes(5), 3, false), clock);

    @Test
    void aCodeWorksOnceForItsOwnNumber() {
        String code = otp.issue(PHONE);
        assertFalse(otp.verify("+21690000001", code));
        assertTrue(otp.verify(PHONE, code));
        assertFalse(otp.verify(PHONE, code));
    }

    @Test
    void aCodeExpires() {
        String code = otp.issue(PHONE);
        clock.now = clock.now.plus(Duration.ofMinutes(6));
        assertFalse(otp.verify(PHONE, code));
    }

    @Test
    void tooManyWrongAttemptsInvalidateTheCode() {
        String code = otp.issue(PHONE);
        String wrong = code.equals("000000") ? "111111" : "000000";
        for (int i = 0; i < 3; i++) {
            assertFalse(otp.verify(PHONE, wrong));
        }
        assertFalse(otp.verify(PHONE, code));
    }

    @Test
    void codesPerHourAreLimited() {
        for (int i = 0; i < OtpService.MAX_CODES_PER_WINDOW; i++) {
            assertNotNull(otp.issue(PHONE));
        }
        assertNull(otp.issue(PHONE));
        clock.now = clock.now.plus(Duration.ofMinutes(61));
        assertNotNull(otp.issue(PHONE));
    }
}
