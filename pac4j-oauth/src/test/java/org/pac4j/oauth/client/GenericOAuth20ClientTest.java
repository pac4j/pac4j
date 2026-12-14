package org.pac4j.oauth.client;

import lombok.val;
import org.junit.jupiter.api.Test;
import org.pac4j.core.profile.converter.*;
import org.pac4j.oauth.profile.generic.GenericOAuth20ProfileDefinition;
import org.reflections.Reflections;

import java.util.Currency;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mockConstruction;
import static org.pac4j.test.util.TestsConstants.CALLBACK_URL;
import static org.pac4j.test.util.TestsConstants.ID;

public class GenericOAuth20ClientTest {
    final static String AGE = "age";
    final static String IS_ADMIN = "is_admin";
    final static String BG_COLOR = "bg_color";
    final static String GENDER = "gender";
    final static String BIRTHDAY = "birthday";
    final static String BLOG = "blog";

    @Test
    public void setProfileAttrs() throws Exception {
        var client = new GenericOAuth20Client();
        Map map = new HashMap();
        map.put(AGE, "Integer|age");
        //map.put("creation_time", "Date:|creation_time");
        map.put(IS_ADMIN, "Boolean|is_admin");
        map.put(BG_COLOR, "Color|bg_color");
        map.put(GENDER, "Gender|gender");
        map.put(BIRTHDAY, "Locale|birthday");
        map.put(ID, "Long|id");
        map.put(BLOG, "URI|blog");
        client.setProfileAttrs(map);
        client.setCallbackUrl(CALLBACK_URL);
        client.init();

        var profileDefinition = (GenericOAuth20ProfileDefinition) client.getConfiguration().getProfileDefinition();
        assertTrue(profileDefinition.getConverters().get(AGE) instanceof IntegerConverter);
        assertTrue(profileDefinition.getConverters().get(IS_ADMIN) instanceof BooleanConverter);
        assertTrue(profileDefinition.getConverters().get(BG_COLOR) instanceof ColorConverter);
        assertTrue(profileDefinition.getConverters().get(GENDER) instanceof GenderConverter);
        assertTrue(profileDefinition.getConverters().get(BIRTHDAY) instanceof LocaleConverter);
        assertTrue(profileDefinition.getConverters().get(ID) instanceof LongConverter);
        assertTrue(profileDefinition.getConverters().get(BLOG) instanceof UrlConverter);
    }

    @Test
    void keepsConfiguredConvertersAfterInitAndReinit() {
        val client = new GenericOAuth20Client();
        client.setCallbackUrl(CALLBACK_URL);
        client.setConverterClasses(List.of(CurrencyConverter.class));
        client.setProfileAttrs(Map.of("currency", "Currency|currency"));
        client.init();
        client.reinit();
        val definition = (GenericOAuth20ProfileDefinition) client.getConfiguration().getProfileDefinition();
        val profile = definition.extractUserProfile("{\"id\":\"1\",\"currency\":\"EUR\"}");
        assertEquals(Currency.getInstance("EUR"), profile.getAttribute("currency"));
    }

    @Test
    void keepsConvertersConfiguredDuringDiscovery() {
        val client = new GenericOAuth20Client();
        client.setCallbackUrl(CALLBACK_URL);
        client.init();

        try (val writer = Executors.newSingleThreadExecutor();
             val discovery = mockConstruction(Reflections.class, (scanner, context) -> {
                 writer.submit(() -> client.setConverterClasses(List.of(CurrencyConverter.class))).get(5, TimeUnit.SECONDS);
             })) {
            val converters = client.getConverters();
            assertEquals(1, discovery.constructed().size());
            assertEquals(List.of(CurrencyConverter.class), converters);
            assertEquals(converters, client.getConverters());
        }
    }

    @Test
    void addsConverterBeforeInitAlongsideDiscoveredConverters() {
        val client = new GenericOAuth20Client();
        client.addAttributeConverter(CurrencyConverter.class);
        client.setCallbackUrl(CALLBACK_URL);
        client.init();
        assertTrue(client.getConverters().contains(CurrencyConverter.class));
        assertTrue(client.getConverters().contains(IntegerConverter.class));
    }

    /**
     * Converts a profile attribute to a currency.
     *
     * @author Jerome Leleu
     * @since 7.0.0
     */
    public static final class CurrencyConverter extends AbstractAttributeConverter {
        public CurrencyConverter() {
            super(Currency.class);
        }

        @Override
        protected Object internalConvert(final Object attribute) {
            return Currency.getInstance(attribute.toString());
        }
    }

}
