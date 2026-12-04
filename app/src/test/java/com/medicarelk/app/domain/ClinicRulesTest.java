package com.medicarelk.app.domain;

import org.junit.Test;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import static org.junit.Assert.*;

public class ClinicRulesTest {
    @Test public void acceptsEquivalentSriLankanContactFormats() {
        assertEquals("+94771234567", Inputs.phone("077 123 4567"));
        assertEquals("+94771234567", Inputs.phone("+94 (77) 123-4567"));
        assertEquals("+94771234567", Inputs.phone("0094771234567"));
        assertEquals("+94771234567", Inputs.phone("94771234567"));
        assertEquals("patient@example.test", Inputs.identifier(" Patient@Example.Test "));
        assertNull(Inputs.email("  "));
    }

    @Test public void rejectsMalformedContactsAndPasswords() {
        assertThrows(Inputs.Invalid.class, () -> Inputs.phone("+1 212 555 0123"));
        assertThrows(Inputs.Invalid.class, () -> Inputs.phone("0112"));
        assertThrows(Inputs.Invalid.class, () -> Inputs.email("test@example"));
        assertThrows(Inputs.Invalid.class, () -> Inputs.email("test@ex-.org"));
        assertThrows(Inputs.Invalid.class, () -> Inputs.password("password", "password"));
        assertThrows(Inputs.Invalid.class, () -> Inputs.password("Study1234", "Study1235"));
        Inputs.password("Study1234", "Study1234");
    }

    @Test public void positionsLeapAndYearBoundaryMonthsOnMonday() {
        assertEquals(LocalDate.of(2024, 1, 29), ClinicTime.gridStart(YearMonth.of(2024, 2)));
        assertEquals(LocalDate.of(2024, 2, 29), YearMonth.of(2024, 2).atEndOfMonth());
        assertEquals(LocalDate.of(2025, 12, 29), ClinicTime.gridStart(YearMonth.of(2026, 1)));
        assertEquals(LocalDate.of(2026, 6, 1), ClinicTime.gridStart(YearMonth.of(2026, 6)));
    }

    @Test public void usesColomboMidnightAndExactRupees() {
        assertEquals(Instant.parse("2024-02-28T18:30:00Z").toEpochMilli(),
                ClinicTime.millis(LocalDate.of(2024, 2, 29)));
        assertEquals("Thursday, 29 February 2024", ClinicTime.date(Instant.parse("2024-02-28T21:00:00Z").toEpochMilli()));
        assertEquals("LKR 2,350.07", ClinicTime.price(235007));
    }
}
