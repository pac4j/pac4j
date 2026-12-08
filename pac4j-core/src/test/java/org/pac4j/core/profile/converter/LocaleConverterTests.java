package org.pac4j.core.profile.converter;

import lombok.val;
import org.junit.jupiter.api.Test;

import java.util.Locale;

import static org.junit.jupiter.api.Assertions.*;

/**
 * This class tests the {@link LocaleConverter} class.
 *
 * @author Jerome Leleu
 * @since 1.0.0
 */
public final class LocaleConverterTests {

    private final LocaleConverter converter = new LocaleConverter();

    @Test
    public void testNull() {
        assertNull(this.converter.convert(null));
    }

    @Test
    public void testNotAString() {
        assertNull(this.converter.convert(Boolean.TRUE));
    }

    @Test
    public void testLanguage() {
        val locale = (Locale) this.converter.convert("fr");
        assertEquals("fr", locale.getLanguage());
    }

    @Test
    public void testLanguageCountry() {
        val locale = (Locale) this.converter.convert(Locale.FRANCE.toString());
        assertEquals(Locale.FRANCE.getLanguage(), locale.getLanguage());
        assertEquals(Locale.FRANCE.getCountry(), locale.getCountry());
    }

    @Test
    public void testBadLocale() {
        assertNull(this.converter.convert("1_2_3"));
    }

    @Test
    public void testLanguageTagWithScript() {
        assertEquals(Locale.forLanguageTag("zh-Hant"), converter.convert("zh-Hant"));
    }

    @Test
    public void testLanguageTagWithScriptAndRegion() {
        assertEquals(Locale.forLanguageTag("zh-Hant-TW"), converter.convert("zh-Hant-TW"));
    }
}
