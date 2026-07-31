package com.ats.platform;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class PlatformApplicationDbUrlTest {

    @Test
    void rewritesBarePostgresUrlToJdbcForm() {
        String jdbc = PlatformApplication.toJdbcUrl("postgres://ats_user:secret@dpg-example.render.com:5432/ats_platform");
        assertEquals("jdbc:postgresql://dpg-example.render.com:5432/ats_platform", jdbc);
    }

    @Test
    void leavesExistingJdbcUrlUntouched() {
        assertNull(PlatformApplication.toJdbcUrl("jdbc:postgresql://localhost:5432/ats_platform"));
    }

    @Test
    void handlesMissingPortWithPostgresDefault() {
        String jdbc = PlatformApplication.toJdbcUrl("postgresql://user:pass@dpg-example.render.com/ats_platform");
        assertEquals("jdbc:postgresql://dpg-example.render.com:5432/ats_platform", jdbc);
    }

    @Test
    void returnsNullForNullInput() {
        assertNull(PlatformApplication.toJdbcUrl(null));
    }
}
