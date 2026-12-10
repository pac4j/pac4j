package org.pac4j.openid4vp.profile;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.EqualsAndHashCode;
import lombok.ToString;
import lombok.val;
import org.pac4j.core.profile.converter.Converters;

import java.io.Serial;
import java.util.Map;

import static org.pac4j.openid4vp.profile.EudiPidProfileDefinition.*;

/**
 * The profile built from the person identification data an EUDI wallet presented.
 *
 * <p>It gives a typed accessor to each attribute of the PID, so that an application reads
 * {@link #isAgeOver18()} rather than casting {@code getAttribute("age_over_18")}. An attribute the holder
 * did not disclose is simply null.</p>
 *
 * @author Jerome LELEU
 * @since 6.6.0
 */
@JsonIgnoreProperties(value = {"givenName", "birthDate", "ageOver18", "ageInYears", "birthPlace", "nationality", "residentAddress",
    "residentCountry", "residentCity", "residentPostalCode", "personalAdministrativeNumber", "issuingAuthority", "issuingCountry",
    "issuanceDate", "expiryDate"}, allowGetters = true)
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = true)
public class EudiPidProfile extends VerifiableCredentialProfile {

    @Serial
    private static final long serialVersionUID = 4152079813275538421L;

    private Object pidAttribute(final String name) {
        val value = getAttribute(name);
        if (value == null && getAttribute(PID_DOCTYPE) instanceof Map<?, ?> pid) {
            return pid.get(name);
        }
        return value;
    }

    private String pidString(final String name) {
        return (String) Converters.STRING.convert(pidAttribute(name));
    }

    @Override
    public String getFirstName() {
        val firstName = super.getFirstName();
        return firstName != null ? firstName : getGivenName();
    }

    @Override
    public String getFamilyName() {
        val familyName = super.getFamilyName();
        return familyName != null ? familyName : pidString(FAMILY_NAME);
    }

    public String getGivenName() {
        return pidString(GIVEN_NAME);
    }

    public String getBirthDate() {
        return pidString(BIRTH_DATE);
    }

    public Boolean isAgeOver18() {
        val value = pidAttribute(AGE_OVER_18);
        return value == null ? null : (Boolean) Converters.BOOLEAN.convert(value);
    }

    public Integer getAgeInYears() {
        return (Integer) PID_AGE.convert(pidAttribute(AGE_IN_YEARS));
    }

    public String getBirthPlace() {
        return pidString(BIRTH_PLACE);
    }

    public String getNationality() {
        return pidString(NATIONALITY);
    }

    public String getResidentAddress() {
        return pidString(RESIDENT_ADDRESS);
    }

    public String getResidentCountry() {
        return pidString(RESIDENT_COUNTRY);
    }

    public String getResidentCity() {
        return pidString(RESIDENT_CITY);
    }

    public String getResidentPostalCode() {
        return pidString(RESIDENT_POSTAL_CODE);
    }

    public String getPersonalAdministrativeNumber() {
        return pidString(PERSONAL_ADMINISTRATIVE_NUMBER);
    }

    public String getIssuingAuthority() {
        return pidString(ISSUING_AUTHORITY);
    }

    public String getIssuingCountry() {
        return pidString(ISSUING_COUNTRY);
    }

    public String getIssuanceDate() {
        return pidString(ISSUANCE_DATE);
    }

    public String getExpiryDate() {
        return pidString(EXPIRY_DATE);
    }
}
