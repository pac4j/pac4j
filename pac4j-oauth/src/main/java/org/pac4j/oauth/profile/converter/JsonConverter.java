package org.pac4j.oauth.profile.converter;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.JsonNode;
import lombok.extern.slf4j.Slf4j;
import lombok.val;
import org.pac4j.core.profile.converter.AttributeConverter;
import org.pac4j.oauth.profile.JsonHelper;

import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * Converts JSON text, a JSON node or decoded JSON attributes into the configured type.
 *
 * @author Jerome Leleu
 * @since 1.9.0
 */
@Slf4j
public final class JsonConverter implements AttributeConverter {

    private final Class<?> clazz;
    private final JavaType targetType;

    /**
     * <p>Constructor for JsonConverter.</p>
     *
     * @param clazz a {@link Class} object
     */
    public JsonConverter(final Class<?> clazz) {
        this(clazz, null);
    }

    /**
     * <p>Constructor for JsonConverter.</p>
     *
     * @param clazz a {@link Class} object
     * @param typeReference a {@link TypeReference} object
     */
    public JsonConverter(final Class<?> clazz, final TypeReference<?> typeReference) {
        this.clazz = clazz;
        this.targetType = JsonHelper.getMapper().constructType(typeReference == null ? clazz : typeReference.getType());
    }

    /** {@inheritDoc} */
    @Override
    public Object convert(final Object attribute) {
        if (clazz.isInstance(attribute) && hasExpectedType(attribute, targetType)) {
            return attribute;
        }
        val mapper = JsonHelper.getMapper();
        try {
            if (attribute instanceof String text) {
                return mapper.readValue(text, targetType);
            } else if (attribute instanceof JsonNode node) {
                return mapper.treeToValue(node, targetType);
            } else if (attribute instanceof Map || attribute instanceof List) {
                return mapper.convertValue(attribute, targetType);
            }
        } catch (final IOException | IllegalArgumentException e) {
            LOGGER.error("Cannot read value", e);
        }
        return null;
    }

    private static boolean hasExpectedType(final Object value, final JavaType type) {
        if (value == null) {
            return true;
        }
        if (!type.getRawClass().isInstance(value)) {
            return false;
        }
        if (type.hasGenericTypes()) {
            if (value instanceof List<?> list && type.isCollectionLikeType()) {
                return list.stream().allMatch(item -> hasExpectedType(item, type.getContentType()));
            }
            if (value instanceof Map<?, ?> map && type.isMapLikeType()) {
                return map.entrySet().stream().allMatch(entry -> hasExpectedType(entry.getKey(), type.getKeyType())
                    && hasExpectedType(entry.getValue(), type.getContentType()));
            }
        }
        return true;
    }
}
