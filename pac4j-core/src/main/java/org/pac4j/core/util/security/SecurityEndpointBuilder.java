package org.pac4j.core.util.security;

import lombok.val;
import org.apache.commons.lang3.StringUtils;
import org.pac4j.core.authorization.authorizer.Authorizer;
import org.pac4j.core.client.BaseClient;
import org.pac4j.core.client.Client;
import org.pac4j.core.config.Config;
import org.pac4j.core.exception.TechnicalException;
import org.pac4j.core.matching.matcher.Matcher;
import org.pac4j.core.util.Pac4jConstants;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Security endpoint builder.
 *
 * @author Jerome LELEU
 * @since 5.5.0
 */
public class SecurityEndpointBuilder {

    private static final AtomicInteger internalNumber = new AtomicInteger(1);

    /**
     * <p>buildConfig.</p>
     *
     * @param endpoint a {@link SecurityEndpoint} object
     * @param parameters a {@link Object} object
     */
    public static void buildConfig(final SecurityEndpoint endpoint, Object... parameters) {
        val paramList = new ArrayList<>();
        for (val parameter : parameters) {
            if (parameter instanceof Collection<?> collection) {
                paramList.addAll(collection);
            } else if (parameter instanceof Object[] objects) {
                paramList.addAll(Arrays.asList(objects));
            } else {
                paramList.add(parameter);
            }
        }
        Config providedConfig = null;
        for (val parameter : paramList) {
            if (parameter instanceof Config supplied) {
                if (providedConfig != null) {
                    throw new TechnicalException("Only one Config can be used");
                }
                providedConfig = supplied;
            }
        }
        val config = providedConfig == null ? new Config() : providedConfig;

        var clients = Pac4jConstants.EMPTY_STRING;
        var authorizers = Pac4jConstants.EMPTY_STRING;
        var matchers = Pac4jConstants.EMPTY_STRING;

        int numString = 0;
        for (val parameter : paramList) {
            if (parameter instanceof String s) {
                if (providedConfig == null) {
                    throw new TechnicalException("Cannot accept strings without a provided Config");
                }
                if (numString == 0) {
                    clients = addElement(s, clients);
                } else if (numString == 1) {
                    authorizers = addRule(s, authorizers);
                } else if (numString == 2) {
                    matchers = addRule(s, matchers);
                } else {
                    throw new TechnicalException("Too many strings used in constructor");
                }
                numString++;
            } else if (parameter instanceof Client client) {
                val clientName = client.getName();
                val configClients = config.getClients();
                if (configClients.findClient(clientName).isEmpty()) {
                    configClients.addClient(client);
                    if (client instanceof BaseClient baseClient) {
                        baseClient.setConfig(config);
                    }
                }
                clients = addElement(clients, clientName);
            } else if (parameter instanceof Authorizer authorizer) {
                var internalName = "$int_authorizer" + internalNumber.getAndIncrement();
                config.addAuthorizer(internalName, authorizer);
                authorizers = addRule(authorizers, internalName);
            } else if (parameter instanceof Matcher matcher) {
                var internalName = "$int_matcher" + internalNumber.getAndIncrement();
                config.addMatcher(internalName, matcher);
                matchers = addRule(matchers, internalName);
            } else if (!(parameter instanceof Config)) {
                throw new TechnicalException("Unsupported parameter type: " + parameter);
            }
        }

        endpoint.setConfig(config);
        if (StringUtils.isNotBlank(clients)) {
            endpoint.setClients(clients);
        }
        if (StringUtils.isNotBlank(authorizers)) {
            endpoint.setAuthorizers(authorizers);
        }
        if (StringUtils.isNotBlank(matchers)) {
            endpoint.setMatchers(matchers);
        }
    }

    private static String addRule(final String rules, final String additionalRules) {
        return Pac4jConstants.ADD_ELEMENT.equals(rules.trim()) ? rules + additionalRules : addElement(rules, additionalRules);
    }

    private static String addElement(final String elements, final String element) {
        if (StringUtils.isBlank(element)) {
            return elements;
        }
        if (StringUtils.isNotBlank(elements)) {
            return elements + Pac4jConstants.ELEMENT_SEPARATOR + element;
        } else {
            return element;
        }
    }
}
