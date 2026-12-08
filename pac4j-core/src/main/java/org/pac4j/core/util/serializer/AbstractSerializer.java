package org.pac4j.core.util.serializer;

import lombok.val;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * The abstract implementation for all serializers: check for nulls and convert strings from or to bytes arrays.
 * Subclasses implement serialization and deserialization in their native representation (strings or bytes).
 *
 * @author Jerome LELEU
 * @since 5.0.0
 */
public abstract class AbstractSerializer implements Serializer {

    /** {@inheritDoc} */
    @Override
    public final String serializeToString(final Object obj) {
        if (obj == null) {
            return null;
        }

        return internalSerializeToString(obj);
    }

    /**
     * <p>internalSerializeToString.</p>
     *
     * @param obj a {@link Object} object
     * @return a {@link String} object
     */
    protected String internalSerializeToString(final Object obj) {
        val bytes = internalSerializeToBytes(obj);
        return bytes == null ? null : Base64.getEncoder().encodeToString(bytes);
    }

    /** {@inheritDoc} */
    @Override
    public final byte[] serializeToBytes(final Object obj) {
        if (obj == null) {
            return null;
        }

        return internalSerializeToBytes(obj);
    }

    /**
     * <p>internalSerializeToBytes.</p>
     *
     * @param obj a {@link Object} object
     * @return an array of {@code byte} objects
     */
    protected byte[] internalSerializeToBytes(final Object obj) {
        val text = internalSerializeToString(obj);
        return text == null ? null : text.getBytes(StandardCharsets.UTF_8);
    }

    /** {@inheritDoc} */
    @Override
    public final Object deserializeFromString(final String encoded) {
        if (encoded == null) {
            return null;
        }

        return internalDeserializeFromString(encoded);
    }

    /**
     * <p>internalDeserializeFromString.</p>
     *
     * @param encoded a {@link String} object
     * @return a {@link Object} object
     */
    protected Object internalDeserializeFromString(final String encoded) {
        val enc = Base64.getDecoder().decode(encoded);
        return internalDeserializeFromBytes(enc);
    }

    /** {@inheritDoc} */
    @Override
    public final Object deserializeFromBytes(final byte[] encoded) {
        if (encoded == null) {
            return null;
        }

        return internalDeserializeFromBytes(encoded);
    }

    /**
     * <p>internalDeserializeFromBytes.</p>
     *
     * @param encoded an array of {@code byte} objects
     * @return a {@link Object} object
     */
    protected Object internalDeserializeFromBytes(final byte[] encoded) {
        return internalDeserializeFromString(new String(encoded, StandardCharsets.UTF_8));
    }
}
