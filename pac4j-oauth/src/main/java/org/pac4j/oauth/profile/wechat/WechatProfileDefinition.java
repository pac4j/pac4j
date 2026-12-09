package org.pac4j.oauth.profile.wechat;

import com.fasterxml.jackson.core.type.TypeReference;
import com.github.scribejava.core.exceptions.OAuthException;
import com.github.scribejava.core.model.Token;
import lombok.val;
import org.apache.commons.lang3.StringUtils;
import org.pac4j.core.profile.converter.Converters;
import org.pac4j.core.profile.converter.GenderConverter;
import org.pac4j.oauth.client.WechatClient;
import org.pac4j.oauth.config.OAuthConfiguration;
import org.pac4j.oauth.profile.JsonHelper;
import org.pac4j.oauth.profile.converter.JsonConverter;
import org.pac4j.oauth.profile.definition.OAuthProfileDefinition;
import org.pac4j.scribe.model.WechatToken;

import java.util.Arrays;
import java.util.List;

import static org.pac4j.core.profile.AttributeLocation.PROFILE_ATTRIBUTE;

/**
 * This class defines the attributes of the Wechat profile.
 *
 * @author zhangzhenli
 * @since 3.1.0
 */
public class WechatProfileDefinition extends OAuthProfileDefinition {

    /** Constant <code>OPENID="openid"</code> */
    public static final String OPENID = "openid";

    /** Constant <code>NICKNAME="nickname"</code> */
    public static final String NICKNAME = "nickname";
    /**
     * Gender, 1 male and 2 female
     */
    public static final String SEX = "sex";

    /** Constant <code>PROVINCE="province"</code> */
    public static final String PROVINCE = "province";

    /** Constant <code>CITY="city"</code> */
    public static final String CITY = "city";
    /**
     * country, For example, China is CN
     */
    public static final String COUNTRY = "country";
    /**
     * User avatar, the last value represents the size of the square avatar (0, 46, 64, 96, 132 values are optional, 0 is 640 * 640
     * square avatar), the item is empty when the user has no avatar
     */
    public static final String HEADIMGURL = "headimgurl";
    /**
     * User privilege information, json array, such as WeChat Waka users (chinaunicom)
     */
    public static final String PRIVILEGE = "privilege";
    /**
     * User union identity. For an application under the WeChat open platform account, the unionid of the same user is unique.
     */
    public static final String UNIONID = "unionid";

    /**
     * <p>Constructor for WechatProfileDefinition.</p>
     */
    public WechatProfileDefinition() {
        super(x -> new WechatProfile());
        Arrays.stream(new String[]{
            OPENID,
            NICKNAME,
            PROVINCE,
            CITY,
            COUNTRY
        }).forEach(a -> primary(a, Converters.STRING));
        primary(PRIVILEGE, new JsonConverter(List.class, new TypeReference<List<String>>() {}));
        primary(UNIONID, Converters.STRING);
        primary(SEX, new GenderConverter("1", "2"));
        primary(HEADIMGURL, Converters.URL);
    }


    /** {@inheritDoc} */
    @Override
    public String getProfileUrl(final Token accessToken, final OAuthConfiguration configuration) {
        if (accessToken instanceof WechatToken token) {
            val path = isBaseScope(token) ? "auth" : "userinfo";
            return "https://api.weixin.qq.com/sns/" + path + "?openid=" + token.getOpenid();
        }
        throw new OAuthException("Token in getProfileUrl is not an WechatToken");
    }

    static boolean isBaseScope(final WechatToken token) {
        return WechatClient.WechatScope.SNSAPI_BASE.name().equalsIgnoreCase(token.getScope());
    }

    /** {@inheritDoc} */
    @Override
    public WechatProfile extractUserProfile(String body) {
        val json = JsonHelper.getFirstNode(body);
        val openid = json == null ? null : json.path(OPENID).textValue();
        if (json == null) {
            raiseProfileExtractionJsonError(body);
        } else if (json.has("errcode")) {
            val code = json.path("errcode").asText();
            if (!"0".equals(code)) {
                throw new OAuthException(json.path("errmsg").asText("error code " + code));
            }
        } else if (StringUtils.isBlank(openid)) {
            raiseProfileExtractionJsonError(body, OPENID);
        }
        val profile = (WechatProfile) newProfile();
        if (StringUtils.isNotBlank(openid)) {
            profile.setId(openid);
        }
        for (val attribute : getPrimaryAttributes()) {
            convertAndAdd(profile, PROFILE_ATTRIBUTE, attribute, JsonHelper.getElement(json, attribute));
        }
        return profile;
    }
}
