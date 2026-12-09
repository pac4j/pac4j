package org.pac4j.oauth.profile.foursquare;

import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.databind.JsonNode;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;

/**
 * This class represents a Foursquare user friend.
 *
 * @author Alexey Ogarkov
 * @since 1.5.0
 */
@Getter
@Setter
@Accessors(chain = true)
public class FoursquareUserFriend implements Serializable {

    @Serial
    private static final long serialVersionUID = 8954533489873703341L;

    private String id;
    private String firstName;
    private String lastName;
    private String gender;
    private String relationship;
    private String photo;
    private String bio;
    private String location;
    private String email;

    @JsonSetter("photo")
    void readPhoto(final JsonNode value) {
        if (value != null && value.isObject()) {
            setPhoto(FoursquareUserPhoto.buildPhotoUrl(value.path("prefix").textValue(), value.path("suffix").textValue()));
        } else {
            setPhoto(value == null ? null : value.textValue());
        }
    }
}
