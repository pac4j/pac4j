package org.pac4j.saml.store;

import com.hazelcast.core.HazelcastInstance;
import com.hazelcast.map.IMap;
import lombok.val;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.opensaml.core.xml.XMLObjectBuilderFactory;
import org.opensaml.saml.common.SAMLObjectBuilder;
import org.opensaml.saml.saml2.core.NameID;
import org.opensaml.saml.saml2.core.impl.NameIDBuilder;
import org.pac4j.saml.util.Configuration;
import org.pac4j.test.util.TestsConstants;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * This is {@link HazelcastSAMLMessageStoreTests} for {@link HazelcastSAMLMessageStore}.
 *
 * @author Francesco Chicchiriccò
 * @since 5.0.1
 */
public class HazelcastSAMLMessageStoreTests implements TestsConstants {

    private final XMLObjectBuilderFactory builderFactory = Configuration.getBuilderFactory();

    private final Map<String, String> backendMap = new HashMap<>();

    @Mock
    private IMap<String, String> storeMapInstance;

    private HazelcastSAMLMessageStore store;

    @BeforeEach
    public void setUp() {
        MockitoAnnotations.openMocks(this);
        when(storeMapInstance.put(anyString(), anyString())).thenAnswer(ic -> {
            backendMap.put(ic.getArgument(0), ic.getArgument(1));
            return ic.getArgument(0);
        });
        when(storeMapInstance.get(anyString())).thenAnswer(ic -> backendMap.get(ic.getArgument(0)));
        when(storeMapInstance.remove(anyString())).thenAnswer(ic -> backendMap.remove(ic.getArgument(0)));

        HazelcastInstance hazelcastInstance = mock(HazelcastInstance.class);
        when(hazelcastInstance.getMap(HazelcastSAMLMessageStore.class.getSimpleName())).
                thenAnswer(ic -> storeMapInstance);

        store = new HazelcastSAMLMessageStore(hazelcastInstance);
    }

    @Test
    public void setGet() {
        @SuppressWarnings("unchecked")
        NameID message = ((SAMLObjectBuilder<NameID>) builderFactory.getBuilder(NameID.DEFAULT_ELEMENT_NAME)).
                buildObject();
        message.setValue("value");

        store.set("id", message);
        verify(storeMapInstance, times(1)).put(eq("id"), eq(Base64.getEncoder().encodeToString(
                Configuration.serializeSamlObject(message).toString().getBytes(StandardCharsets.UTF_8))));

        assertEquals(message.getValue(), ((NameID) store.get("id").get()).getValue());
        verify(storeMapInstance, times(1)).remove(eq("id"));

        assertTrue(store.get("id").isEmpty());
    }

    @Test
    public void returnsTheMessageActuallyRemovedAfterAReplacement() {
        val message = new NameIDBuilder().buildObject();
        message.setValue("original");
        store.set("id", message);
        message.setValue("updated");
        store.set("replacement", message);
        doAnswer(invocation -> {
            backendMap.put("id", backendMap.remove("replacement"));
            return backendMap.remove("id");
        }).when(storeMapInstance).remove("id");

        assertEquals("updated", ((NameID) store.get("id").orElseThrow()).getValue());
    }

    @Test
    public void getEmpty() {
        assertTrue(store.get("notfound").isEmpty());
        verify(storeMapInstance).remove("notfound");
    }

    @Test
    public void removeEmpty() {
        store.remove("notfound");
        verify(storeMapInstance, times(1)).remove(eq("notfound"));
    }
}
