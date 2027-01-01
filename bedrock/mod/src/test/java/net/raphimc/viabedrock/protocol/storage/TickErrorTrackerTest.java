package net.raphimc.viabedrock.protocol.storage;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class TickErrorTrackerTest {

    @Test
    void onlyGivesUpWhenTicksKeepFailing() {
        final TickErrorTracker errors = new TickErrorTracker();
        for (int i = 1; i < TickErrorTracker.MAX_ERRORS; i++) {
            assertFalse(errors.failed(i));
        }
        assertFalse(errors.shouldLog());
        assertTrue(errors.failed(TickErrorTracker.MAX_ERRORS));
    }

    @Test
    void oldErrorsAreForgotten() {
        final TickErrorTracker errors = new TickErrorTracker();
        for (int i = 0; i < TickErrorTracker.MAX_ERRORS * 3; i++) {
            assertFalse(errors.failed(i * (TickErrorTracker.WINDOW / 50)));
        }
    }

}
