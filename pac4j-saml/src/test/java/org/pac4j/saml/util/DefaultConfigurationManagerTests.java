package org.pac4j.saml.util;

import lombok.val;
import net.shibboleth.shared.xml.impl.BasicParserPool;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mockito;
import org.opensaml.core.config.ConfigurationService;
import org.opensaml.core.xml.schema.XSString;
import org.opensaml.core.xml.schema.impl.XSStringBuilder;
import org.opensaml.core.xml.config.XMLObjectProviderRegistrySupport;
import org.opensaml.xmlsec.config.DecryptionParserPool;

import javax.xml.namespace.QName;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.validation.Schema;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests {@link DefaultConfigurationManager}, and in particular the fallback on the JDK parser when the
 * XML parser in use rejects the {@code jdk.xml.*} attributes set by the OpenSAML initializers.
 *
 * @since 6.5.7
 * @author Jerome LELEU
 */
class DefaultConfigurationManagerTests {

    private static final String DOCUMENT_BUILDER_FACTORY_PROPERTY = "javax.xml.parsers.DocumentBuilderFactory";

    @AfterEach
    void clearParserFactory() {
        System.clearProperty(DOCUMENT_BUILDER_FACTORY_PROPERTY);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void bootstrapUsesTheManagersPoolOrProvidesADefault(final boolean suppliesPool) throws Exception {
        val original = Configuration.getParserPool();
        val configuredPool = suppliesPool ? original : null;
        try (val managers = Mockito.mockConstruction(DefaultConfigurationManager.class, (manager, context) ->
                Mockito.doAnswer(call -> {
                    XMLObjectProviderRegistrySupport.setParserPool(configuredPool);
                    return null;
                }).when(manager).configure())) {
            val bootstrap = Configuration.class.getDeclaredMethod("bootstrap");
            bootstrap.setAccessible(true);
            bootstrap.invoke(null);
            assertFalse(managers.constructed().isEmpty());
            if (suppliesPool) {
                assertSame(configuredPool, Configuration.getParserPool());
            } else {
                val pool = assertInstanceOf(BasicParserPool.class, Configuration.getParserPool());
                assertEquals(1_000, pool.getMaxPoolSize());
                assertTrue(pool.isInitialized());
            }
        } finally {
            XMLObjectProviderRegistrySupport.setParserPool(original);
        }
    }

    @Test
    void serializesAnExtensionWithARegisteredSchemaType() {
        val label = new XSStringBuilder().buildObject(new QName("urn:example:directory", "Label", "dir"), XSString.TYPE_NAME);
        label.setValue("Directory");
        val xml = Configuration.serializeSamlObject(label).toString();
        val stored = assertInstanceOf(XSString.class, Configuration.deserializeSamlObject(xml).orElseThrow());
        assertEquals(label.getValue(), stored.getValue());
    }

    @Test
    void testOpenSamlIsInitializedWithTheJdkParser() {
        new DefaultConfigurationManager().configure();

        assertParserPoolsAreUsable();
        assertNull(System.getProperty(DOCUMENT_BUILDER_FACTORY_PROPERTY),
            "the JDK parser supports the attributes, so no override should have been left behind");
    }

    @Test
    void testOpenSamlIsInitializedWhenTheParserRejectsTheJdkAttributes() {
        val factory = JdkAttributeRejectingDocumentBuilderFactory.class.getName();
        System.setProperty(DOCUMENT_BUILDER_FACTORY_PROPERTY, factory);

        new DefaultConfigurationManager().configure();

        assertParserPoolsAreUsable();
        assertEquals(factory, System.getProperty(DOCUMENT_BUILDER_FACTORY_PROPERTY),
            "the parser configured by the application must be restored once OpenSAML is initialized");
    }

    private static void assertParserPoolsAreUsable() {
        val parserPool = XMLObjectProviderRegistrySupport.getParserPool();
        assertNotNull(parserPool);

        val decryptionParserPool = ConfigurationService.get(DecryptionParserPool.class);
        assertNotNull(decryptionParserPool, "DecryptionParserPool must be registered, Decrypter requires it");

        try {
            val xml = new ByteArrayInputStream("<test/>".getBytes(StandardCharsets.UTF_8));
            assertNotNull(parserPool.parse(xml).getDocumentElement());
            assertNotNull(decryptionParserPool.getParserPool().parse(
                new ByteArrayInputStream("<test/>".getBytes(StandardCharsets.UTF_8))).getDocumentElement());
        } catch (final Exception e) {
            throw new AssertionError("the parser pools built during initialization must be usable", e);
        }
    }

    /**
     * A parser factory that refuses the {@code jdk.xml.*} attributes, the way a standalone Apache Xerces does.
     */
    public static class JdkAttributeRejectingDocumentBuilderFactory extends DocumentBuilderFactory {

        private final DocumentBuilderFactory delegate = newDefaultInstance();

        @Override
        public void setAttribute(final String name, final Object value) {
            if (name.startsWith("jdk.xml.")) {
                throw new IllegalArgumentException("Property '" + name + "' is not recognized.");
            }
            delegate.setAttribute(name, value);
        }

        @Override
        public Object getAttribute(final String name) {
            return delegate.getAttribute(name);
        }

        @Override
        public void setFeature(final String name, final boolean value) throws ParserConfigurationException {
            delegate.setFeature(name, value);
        }

        @Override
        public boolean getFeature(final String name) throws ParserConfigurationException {
            return delegate.getFeature(name);
        }

        @Override
        public DocumentBuilder newDocumentBuilder() throws ParserConfigurationException {
            return delegate.newDocumentBuilder();
        }

        @Override
        public void setNamespaceAware(final boolean value) {
            delegate.setNamespaceAware(value);
        }

        @Override
        public boolean isNamespaceAware() {
            return delegate.isNamespaceAware();
        }

        @Override
        public void setValidating(final boolean value) {
            delegate.setValidating(value);
        }

        @Override
        public boolean isValidating() {
            return delegate.isValidating();
        }

        @Override
        public void setIgnoringElementContentWhitespace(final boolean value) {
            delegate.setIgnoringElementContentWhitespace(value);
        }

        @Override
        public boolean isIgnoringElementContentWhitespace() {
            return delegate.isIgnoringElementContentWhitespace();
        }

        @Override
        public void setExpandEntityReferences(final boolean value) {
            delegate.setExpandEntityReferences(value);
        }

        @Override
        public boolean isExpandEntityReferences() {
            return delegate.isExpandEntityReferences();
        }

        @Override
        public void setIgnoringComments(final boolean value) {
            delegate.setIgnoringComments(value);
        }

        @Override
        public boolean isIgnoringComments() {
            return delegate.isIgnoringComments();
        }

        @Override
        public void setCoalescing(final boolean value) {
            delegate.setCoalescing(value);
        }

        @Override
        public boolean isCoalescing() {
            return delegate.isCoalescing();
        }

        @Override
        public void setXIncludeAware(final boolean value) {
            delegate.setXIncludeAware(value);
        }

        @Override
        public boolean isXIncludeAware() {
            return delegate.isXIncludeAware();
        }

        @Override
        public void setSchema(final Schema schema) {
            delegate.setSchema(schema);
        }

        @Override
        public Schema getSchema() {
            return delegate.getSchema();
        }
    }
}
