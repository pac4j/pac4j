package org.pac4j.openid4vp.dcql;

import lombok.experimental.UtilityClass;
import org.pac4j.core.exception.TechnicalException;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Reading the parsed JSON of a query: the members are typed here, so that a malformed query fails with a
 * message naming the member rather than with a class cast.
 *
 * @author Jerome LELEU
 * @since 6.6.0
 */
@UtilityClass
class DcqlMembers {

    /** Keep copy-on-write iteration semantics and make ordinary lists extensible by the builder. */
    <T> List<T> mutableList(final List<T> items) {
        return items == null || items instanceof CopyOnWriteArrayList<?> ? items : new ArrayList<>(items);
    }

    @SuppressWarnings("unchecked")
    Map<String, Object> object(final Object value) {
        if (value instanceof Map) {
            return (Map<String, Object>) value;
        }
        throw new TechnicalException("a JSON object was expected in the DCQL query, got: " + value);
    }

    List<Object> list(final Map<String, Object> json, final String member) {
        final Object value = json.get(member);
        if (value == null) {
            return List.of();
        }
        if (value instanceof List) {
            return (List<Object>) value;
        }
        throw new TechnicalException("a JSON array was expected for the DCQL member " + member + ", got: " + value);
    }

    List<String> strings(final Object value) {
        if (value instanceof List<?> items) {
            return items.stream().map(item -> {
                if (item instanceof String string) {
                    return string;
                }
                throw new TechnicalException("a string was expected in the DCQL query, got: " + item);
            }).toList();
        }
        throw new TechnicalException("an array of strings was expected in the DCQL query, got: " + value);
    }

    String string(final Map<String, Object> json, final String member) {
        final Object value = json.get(member);
        if (value == null || value instanceof String) {
            return (String) value;
        }
        throw new TechnicalException("a string was expected for the DCQL member " + member + ", got: " + value);
    }

    Boolean bool(final Map<String, Object> json, final String member) {
        final Object value = json.get(member);
        if (value == null || value instanceof Boolean) {
            return (Boolean) value;
        }
        throw new TechnicalException("a boolean was expected for the DCQL member " + member + ", got: " + value);
    }

    /** A supported Java list index, or -1 for any other path segment. */
    int pathIndex(final Object segment) {
        if (segment instanceof Integer index && index >= 0) {
            return index;
        }
        if (segment instanceof Long index && index >= 0 && index <= Integer.MAX_VALUE) {
            return index.intValue();
        }
        return -1;
    }

    /** Normalize an integer index in a parsed path. */
    Object pathSegment(final Object value) {
        if (value instanceof Integer || value instanceof Long) {
            final int index = pathIndex(value);
            if (index < 0) {
                throw new TechnicalException("a claim path index is outside the supported range");
            }
            return index;
        }
        return value;
    }
}
