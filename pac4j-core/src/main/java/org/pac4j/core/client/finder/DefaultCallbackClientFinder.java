package org.pac4j.core.client.finder;

import lombok.extern.slf4j.Slf4j;
import lombok.val;
import org.apache.commons.lang3.StringUtils;
import org.pac4j.core.client.Client;
import org.pac4j.core.client.Clients;
import org.pac4j.core.client.IndirectClient;
import org.pac4j.core.context.WebContext;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Find the right client on the callback.
 *
 * @author Jerome Leleu
 * @since 3.0.0
 */
@Slf4j
public class DefaultCallbackClientFinder implements ClientFinder {

    /**
     * <p>Constructor for DefaultCallbackClientFinder.</p>
     */
    public DefaultCallbackClientFinder() {}

    /** {@inheritDoc} */
    @Override
    public List<Client> find(final Clients clients, final WebContext context, final String clientNames) {

        List<Client> result = new ArrayList<>();
        List<Client> indirectClients = new ArrayList<>();

        for (val client : clients.findAllClients()) {
            if (client instanceof IndirectClient indirectClient) {
                indirectClients.add(client);
                // no full initialization here: a client whose identity provider is down would block the callbacks of the others
                indirectClient.initUrlResolvers();
                if (indirectClient.getCallbackUrlResolver().matches(indirectClient.getName(), context)) {
                    result.add(indirectClient);
                }
            }
        }
        LOGGER.debug("result: {}", result.stream().map(Client::getName).collect(Collectors.toList()));

        // fallback: no client found and we have a default client, use it
        if (result.isEmpty() && StringUtils.isNotBlank(clientNames)) {
            val defaultClient = clients.findClient(clientNames).filter(IndirectClient.class::isInstance);
            if (defaultClient.isPresent()) {
                LOGGER.debug("Defaulting to the configured client: {}", defaultClient);
                result.add(defaultClient.get());
            }
        }
        // fallback: no client found and we only have one indirect client, use it
        if (result.isEmpty() && indirectClients.size() == 1) {
            LOGGER.debug("Defaulting to the only client: {}", indirectClients.get(0));
            result.addAll(indirectClients);
        }

        return result;
    }
}
