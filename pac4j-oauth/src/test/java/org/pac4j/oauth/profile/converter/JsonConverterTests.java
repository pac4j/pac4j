package org.pac4j.oauth.profile.converter;

import com.fasterxml.jackson.core.type.TypeReference;
import lombok.val;
import org.junit.jupiter.api.Test;
import org.pac4j.test.util.TestsConstants;
import org.pac4j.oauth.profile.JsonHelper;
import org.pac4j.oauth.profile.facebook.FacebookObject;
import org.pac4j.oauth.profile.facebook.FacebookProfile;
import org.pac4j.oauth.profile.facebook.FacebookProfileDefinition;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests the {@link JsonConverter}.
 *
 * @author Jerome Leleu
 * @since 1.9.0
 */
public final class JsonConverterTests implements TestsConstants {

    private final static JsonConverter OBJECT_CONVERTER = new JsonConverter(FacebookObject.class);
    private final static JsonConverter LIST_CONVERTER = new JsonConverter(List.class, new TypeReference<List<FacebookObject>>(){});

    private final static String ONE_JSON = "{ \"id\": \"x\", \"name\": \"y\" }";
    private final static String JSON = "[" + ONE_JSON + "]";

    @Test
    public void testNull() {
        assertNull(OBJECT_CONVERTER.convert(null));
        assertNull(LIST_CONVERTER.convert(null));
    }

    @Test
    public void testBadType() {
        assertNull(OBJECT_CONVERTER.convert(1));
        assertNull(LIST_CONVERTER.convert(1));
    }

    @Test
    public void testString() {
        val object = (FacebookObject) OBJECT_CONVERTER.convert(ONE_JSON);
        assertNotNull(object);
        assertEquals("x", object.getId());
        assertEquals("y", object.getName());
    }

    @Test
    public void testJsonNode() {
        val node = JsonHelper.getFirstNode(ONE_JSON);
        val object = (FacebookObject) OBJECT_CONVERTER.convert(node);
        assertNotNull(object);
        assertEquals("x", object.getId());
        assertEquals("y", object.getName());
    }

    @Test
    public void testObject() {
        val object = new FacebookObject();
        assertSame(object, OBJECT_CONVERTER.convert(object));
    }

    @Test
    public void testStringForListConverter() {
        val objects = (List<FacebookObject>) LIST_CONVERTER.convert(JSON);
        assertNotNull(objects);
        assertEquals(1, objects.size());
        val object = objects.get(0);
        assertEquals("x", object.getId());
        assertEquals("y", object.getName());
    }

    @Test
    public void testJsonNodeForListConverter() {
        val node = JsonHelper.getFirstNode(JSON);
        val objects = (List<FacebookObject>) LIST_CONVERTER.convert(node);
        assertNotNull(objects);
        assertEquals(1, objects.size());
        val object = objects.get(0);
        assertEquals("x", object.getId());
        assertEquals("y", object.getName());
    }

    @Test
    public void testListObjectForListConverter() {
        final Collection<FacebookObject> list = new ArrayList<>();
        list.add(new FacebookObject());
        val objects = (List<FacebookObject>) LIST_CONVERTER.convert(list);
        assertSame(list, objects);
        assertEquals(1, objects.size());
        assertNotNull(objects.get(0));
    }

    @Test
    void rebuildsTypedAttributesFromDecodedJson() throws Exception {
        val attributes = JsonHelper.getMapper().readValue("""
            {"languages":[{"id":"en","name":"English"}],"hometown":{"id":"city","name":"Oxford"}}
            """, new TypeReference<Map<String, Object>>() {});
        val profile = new FacebookProfile();
        new FacebookProfileDefinition().convertAndAdd(profile, attributes, null);
        assertAll(
            () -> assertEquals("English", profile.getLanguages().getFirst().getName()),
            () -> assertEquals("Oxford", profile.getHometown().getName()));
    }

    @Test
    void convertsNestedContainersToTheRequestedElementType() {
        val converter = new JsonConverter(List.class, new TypeReference<List<Map<String, FacebookObject>>>() {});
        val raw = List.of(Map.of("language", Map.of("name", "English")));
        val converted = (List<Map<String, FacebookObject>>) converter.convert(raw);
        assertEquals("English", converted.getFirst().get("language").getName());
        assertSame(converted, converter.convert(converted));
    }
}
