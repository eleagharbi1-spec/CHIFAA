package tn.chifaa.api.config;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

import javax.sql.DataSource;

import com.zaxxer.hikari.HikariDataSource;
import org.springframework.boot.jdbc.autoconfigure.DataSourceProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.datasource.DelegatingDataSource;

/**
 * Chaque connexion reçoit la clé de chiffrement avant d'être utilisée.
 *
 * <p>La clé passe en paramètre de requête ($1) : elle n'apparaît pas dans les journaux
 * de PostgreSQL. Elle reste dans la mémoire du serveur, jamais dans la base.</p>
 */
@Configuration
public class DatabaseConfig {

    @Bean
    public DataSource dataSource(DataSourceProperties properties, ChifaaProperties chifaa) {
        HikariDataSource pool = properties.initializeDataSourceBuilder()
                .type(HikariDataSource.class).build();
        pool.setPoolName("chifaa");
        return new KeyedDataSource(pool, chifaa.encryptionKey());
    }

    static final class KeyedDataSource extends DelegatingDataSource {
        private final String key;

        KeyedDataSource(DataSource target, String key) {
            super(target);
            this.key = key;
        }

        @Override
        public Connection getConnection() throws SQLException {
            return withKey(super.getConnection());
        }

        @Override
        public Connection getConnection(String username, String password) throws SQLException {
            return withKey(super.getConnection(username, password));
        }

        private Connection withKey(Connection connection) throws SQLException {
            try (PreparedStatement statement =
                         connection.prepareStatement("SELECT set_config('app.encryption_key', ?, false)")) {
                statement.setString(1, key);
                statement.execute();
                return connection;
            } catch (SQLException e) {
                connection.close();
                throw e;
            }
        }
    }
}
