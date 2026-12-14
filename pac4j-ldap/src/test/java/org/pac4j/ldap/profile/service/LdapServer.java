package org.pac4j.ldap.profile.service;

import com.unboundid.ldap.listener.InMemoryDirectoryServer;
import com.unboundid.ldap.listener.InMemoryDirectoryServerConfig;
import com.unboundid.ldap.listener.InMemoryListenerConfig;
import com.unboundid.ldap.listener.interceptor.InMemoryInterceptedModifyRequest;
import com.unboundid.ldap.listener.interceptor.InMemoryOperationInterceptor;
import com.unboundid.ldap.sdk.LDAPException;
import com.unboundid.ldap.sdk.ResultCode;
import com.unboundid.ldif.LDIFException;
import lombok.Setter;
import lombok.val;
import org.pac4j.test.util.TestsConstants;

/**
 * Simulates a basic LDAP server.
 *
 * @author Jerome Leleu
 * @since 1.8.0
 */
public final class LdapServer implements TestsConstants {

    public final static String BASE_DN = "dc=example,dc=com";
    public final static String BASE_PEOPLE_DN = "ou=people,dc=example,dc=com";
    private int port;
    public final static String CN = "cn";
    public final static String SN = "sn";
    public final static String ROLE = "role";
    public final static String ROLE1 = "role1";
    public final static String ROLE2 = "role2";

    private InMemoryDirectoryServer ds;

    @Setter
    private volatile String undefinedAttribute;

    public void start() {
        for (port = 33389; port < 35000; port++) {
            try {
                startServer();
                return;
            } catch (final LDAPException e) {
                if (e.getResultCode() == ResultCode.LOCAL_ERROR) {
                    // ignore and try with the next port
                    System.out.println("Port already in use: " + port + ". Trying next one...");
                } else {
                    throw new RuntimeException(e);
                }
            } catch (final Exception e) {
                throw new RuntimeException(e);
            }
        }
    }

    protected void startServer() throws LDAPException, LDIFException {
        val dsConfig = new InMemoryDirectoryServerConfig(BASE_DN);
        dsConfig.setSchema(null);
        dsConfig.addInMemoryOperationInterceptor(new InMemoryOperationInterceptor() {
            @Override
            public void processModifyRequest(final InMemoryInterceptedModifyRequest request) throws LDAPException {
                for (val change : request.getRequest().getModifications()) {
                    if (change.getAttributeName().equalsIgnoreCase(undefinedAttribute)) {
                        throw new LDAPException(ResultCode.UNDEFINED_ATTRIBUTE_TYPE, change.getAttributeName());
                    }
                }
            }
        });
        dsConfig.setEnforceAttributeSyntaxCompliance(false);
        dsConfig.setEnforceSingleStructuralObjectClass(false);
        dsConfig.setListenerConfigs(new InMemoryListenerConfig("myListener", null, port, null, null, null));
        dsConfig.addAdditionalBindCredentials(CN + "=" + GOOD_USERNAME + "," + BASE_PEOPLE_DN, PASSWORD);
        dsConfig.addAdditionalBindCredentials(CN + "=" + GOOD_USERNAME2 + "," + BASE_PEOPLE_DN, PASSWORD);
        this.ds = new InMemoryDirectoryServer(dsConfig);
        this.ds.add("dn: " + BASE_DN, "objectClass: organizationalUnit", "objectClass: top");
        this.ds.add("dn: " + BASE_PEOPLE_DN, "objectClass: organizationalUnit");
        this.ds.add("dn: " + CN + "=" + GOOD_USERNAME + "," + BASE_PEOPLE_DN, CN + ": " + GOOD_USERNAME, SN + ": "
            + FIRSTNAME_VALUE, "objectClass: person");
        this.ds.add("dn: " + CN + "=" + GOOD_USERNAME2 + "," + BASE_PEOPLE_DN, ROLE + ": " + ROLE1, ROLE + ": " + ROLE2,
            "objectClass: person");

        //Debug.setEnabled(true);

        this.ds.startListening();
    }

    public void stop() {
        this.ds.shutDown(true);
    }

    public int getPort() {
        return this.port;
    }
}
