package org.pac4j.oauth.profile.facebook.converter;

import lombok.val;
import org.pac4j.core.profile.converter.AttributeConverter;
import org.pac4j.core.util.Pac4jConstants;
import org.pac4j.oauth.profile.facebook.FacebookRelationshipStatus;

import java.util.Locale;

/**
 * This class converts a String into a FacebookRelationshipStatus.
 *
 * @author Jerome Leleu
 * @since 1.0.0
 */
public final class FacebookRelationshipStatusConverter implements AttributeConverter {

    /** {@inheritDoc} */
    @Override
    public FacebookRelationshipStatus convert(final Object attribute) {
        if (attribute instanceof FacebookRelationshipStatus status) {
            return status;
        }
        if (!(attribute instanceof String text)) {
            return null;
        }
        val normalized = text.toLowerCase(Locale.ROOT).replace('_', ' ').replace("'", Pac4jConstants.EMPTY_STRING);
        return switch (normalized) {
            case "single" -> FacebookRelationshipStatus.SINGLE;
            case "in a relationship" -> FacebookRelationshipStatus.IN_A_RELATIONSHIP;
            case "engaged" -> FacebookRelationshipStatus.ENGAGED;
            case "married" -> FacebookRelationshipStatus.MARRIED;
            case "its complicated" -> FacebookRelationshipStatus.ITS_COMPLICATED;
            case "in an open relationship" -> FacebookRelationshipStatus.IN_AN_OPEN_RELATIONSHIP;
            case "widowed" -> FacebookRelationshipStatus.WIDOWED;
            case "separated" -> FacebookRelationshipStatus.SEPARATED;
            case "divorced" -> FacebookRelationshipStatus.DIVORCED;
            case "in a civil union" -> FacebookRelationshipStatus.IN_A_CIVIL_UNION;
            case "in a domestic partnership" -> FacebookRelationshipStatus.IN_A_DOMESTIC_PARTNERSHIP;
            default -> null;
        };
    }
}
