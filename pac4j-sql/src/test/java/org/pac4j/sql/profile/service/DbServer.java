package org.pac4j.sql.profile.service;

import lombok.val;
import org.h2.jdbcx.JdbcConnectionPool;
import org.pac4j.core.credentials.password.PasswordEncoder;
import org.pac4j.core.credentials.password.SpringSecurityPasswordEncoder;
import org.pac4j.core.profile.service.AbstractProfileService;
import org.pac4j.core.util.Pac4jConstants;
import org.pac4j.test.util.TestsConstants;
import org.springframework.security.crypto.password.StandardPasswordEncoder;

import javax.sql.DataSource;
import java.sql.SQLException;

/**
 * Simulates a basic DB server.
 *
 * @author Jerome Leleu
 * @since 1.8.0
 */
public final class DbServer implements TestsConstants {

    public final static PasswordEncoder PASSWORD_ENCODER = new SpringSecurityPasswordEncoder(new StandardPasswordEncoder(SALT));

    public DataSource start() throws SQLException {
        val ds = JdbcConnectionPool.create("jdbc:h2:mem:test", Pac4jConstants.USERNAME, Pac4jConstants.PASSWORD);
        try (val connection = ds.getConnection(); val statement = connection.createStatement()) {
            statement.executeUpdate("create table users (" + AbstractProfileService.ID + " int primary key, "
                + Pac4jConstants.USERNAME + " varchar(100), " + Pac4jConstants.PASSWORD + " varchar(300), "
                + FIRSTNAME + " varchar(100), " + AbstractProfileService.LINKEDID + " varchar(100), "
                + AbstractProfileService.SERIALIZED_PROFILE + " varchar(6000))");
            val password = PASSWORD_ENCODER.encode(PASSWORD);
            try (val insert = connection.prepareStatement("insert into users values (?, ?, ?, ?, '', ?)")) {
                for (var id = 1; id <= 3; id++) {
                    insert.setInt(1, id);
                    insert.setString(2, id == 1 ? GOOD_USERNAME : MULTIPLE_USERNAME);
                    insert.setString(3, password);
                    insert.setString(4, id == 1 ? FIRSTNAME_VALUE : "");
                    insert.setString(5, id == 1 ? null : "");
                    insert.executeUpdate();
                }
            }
        }
        return ds;
    }
}
