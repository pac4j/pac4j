package org.pac4j.sql.profile.service;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.Accessors;
import lombok.val;
import org.pac4j.core.credentials.password.PasswordEncoder;
import org.pac4j.core.exception.TechnicalException;
import org.pac4j.core.profile.definition.CommonProfileDefinition;
import org.pac4j.core.profile.service.AbstractProfileService;
import org.pac4j.core.util.serializer.JsonSerializer;
import org.pac4j.sql.profile.DbProfile;

import javax.sql.DataSource;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.StringJoiner;
import java.util.TreeMap;

import static org.pac4j.core.util.CommonHelper.assertNotBlank;
import static org.pac4j.core.util.CommonHelper.assertNotNull;

/**
 * The DB profile service (which supersedes the DB authenticator).
 *
 * @author Jerome Leleu
 * @since 2.0.0
 */
@Getter
@ToString(callSuper = true)
@Accessors(chain = true)
public class DbProfileService extends AbstractProfileService<DbProfile> {

    private String usersTable = "users";

    @Setter
    private DataSource dataSource;

    /**
     * <p>Constructor for DbProfileService.</p>
     */
    public DbProfileService() {
        super.setSerializer(new JsonSerializer(DbProfile.class));
    }

    /**
     * <p>Constructor for DbProfileService.</p>
     *
     * @param dataSource a DataSource object
     */
    public DbProfileService(final DataSource dataSource) {
        this();
        this.dataSource = dataSource;
    }

    /**
     * <p>Constructor for DbProfileService.</p>
     *
     * @param dataSource a DataSource object
     * @param passwordEncoder a {@link PasswordEncoder} object
     */
    public DbProfileService(final DataSource dataSource, final PasswordEncoder passwordEncoder) {
        this(dataSource);
        setPasswordEncoder(passwordEncoder);
    }

    /** {@inheritDoc} */
    @Override
    protected void internalInit(final boolean forceReinit) {
        assertNotNull("passwordEncoder", getPasswordEncoder());
        assertNotNull("dataSource", this.dataSource);

        setProfileDefinitionIfUndefined(new CommonProfileDefinition(x -> new DbProfile()));

        super.internalInit(forceReinit);
    }

    /** {@inheritDoc} */
    @Override
    protected void insert(final Map<String, Object> attributes) {
        val query = "insert into " + usersTable + " (" + buildAttributesList(attributes.keySet()) + ") values ("
            + buildAttributesList(Collections.nCopies(attributes.size(), "?")) + ")";
        execute(query, attributes.values().toArray());
    }

    /** {@inheritDoc} */
    @Override
    @SuppressFBWarnings(value = "SQL_PREPARED_STATEMENT_GENERATED_FROM_NONCONSTANT_STRING",
        justification = "Table and column names come from service configuration. All profile values are bound separately.")
    protected void update(final Map<String, Object> attributes) {
        val idAttribute = getIdAttribute();
        val id = attributes.get(idAttribute);
        assertNotNull(idAttribute, id);
        val assignments = new StringJoiner(",");
        val values = new ArrayList<>();
        for (val entry : attributes.entrySet()) {
            if (!idAttribute.equals(entry.getKey())) {
                assignments.add(entry.getKey() + " = ?");
                values.add(entry.getValue());
            }
        }
        values.add(id);
        val query = "update " + usersTable + " set " + assignments + " where " + idAttribute + " = ?";
        execute(query, values.toArray());
    }

    /** {@inheritDoc} */
    @Override
    protected void deleteById(final String id) {
        val query = "delete from " + usersTable + " where " + getIdAttribute() + " = ?";
        execute(query, id);
    }

    /**
     * Execute a SQL update with positional JDBC parameters.
     *
     * @param query SQL with a question mark for each value
     * @param args parameter values in SQL order
     */
    protected void execute(final String query, final Object... args) {
        logger.debug("Execute query: {}", query);
        try (val connection = dataSource.getConnection(); val statement = connection.prepareStatement(query)) {
            for (var i = 0; i < args.length; i++) {
                statement.setObject(i + 1, args[i]);
            }
            statement.executeUpdate();
        } catch (final SQLException e) {
            throw new TechnicalException("Could not execute profile update", e);
        }
    }

    /** {@inheritDoc} */
    @Override
    protected List<Map<String, Object>> read(final List<String> names, final String key, final String value) {
        val query = "select " + buildAttributesList(names) + " from " + usersTable + " where " + key + " = ?";
        logger.debug("Query: {} for key: {}", query, key);
        try (val connection = dataSource.getConnection(); val statement = connection.prepareStatement(query)) {
            statement.setString(1, value);
            // Two rows suffice to detect a duplicate account.
            statement.setMaxRows(2);
            try (val results = statement.executeQuery()) {
                val metadata = results.getMetaData();
                final List<Map<String, Object>> rows = new ArrayList<>();
                while (results.next()) {
                    val row = new TreeMap<String, Object>(String.CASE_INSENSITIVE_ORDER);
                    for (var i = 1; i <= metadata.getColumnCount(); i++) {
                        val label = metadata.getColumnLabel(i);
                        val field = SERIALIZED_PROFILE.equalsIgnoreCase(label) ? results.getString(i) : results.getObject(i);
                        row.put(label.toLowerCase(Locale.ROOT), field);
                        val quoted = '"' + label.replace("\"", "\"\"") + '"';
                        if (names.contains(quoted)) {
                            row.put(quoted, field);
                        }
                    }
                    rows.add(row);
                }
                return rows;
            }
        } catch (final SQLException e) {
            throw new TechnicalException("Could not read profiles", e);
        }
    }

    /**
     * <p>buildAttributesList.</p>
     *
     * @param names a {@link List} object
     * @return a {@link String} object
     */
    protected String buildAttributesList(final Iterable<String> names) {
        return String.join(",", names);
    }

    /**
     * <p>Setter for the field <code>usersTable</code>.</p>
     *
     * @param usersTable a {@link String} object
     */
    public void setUsersTable(final String usersTable) {
        assertNotBlank("usersTable", usersTable);
        this.usersTable = usersTable;
    }
}
