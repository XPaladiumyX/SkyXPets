package net.skyxnetwork.skyxpets.data;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.logging.Logger;
import javax.sql.DataSource;
import net.skyxnetwork.skyxpets.config.DatabaseSettings;

public final class Database implements AutoCloseable {
   private final HikariDataSource dataSource;
   private final Logger logger;

   public Database(DatabaseSettings settings, Logger logger) {
      this.logger = logger;
      HikariConfig config = new HikariConfig();
      config.setDriverClassName("org.mariadb.jdbc.Driver");
      config.setJdbcUrl(settings.jdbcUrl());
      config.setUsername(settings.username());
      config.setPassword(settings.password());
      config.setMaximumPoolSize(settings.poolSize());
      config.setMinimumIdle(0);
      config.setIdleTimeout(60_000L);
      config.setMaxLifetime(600_000L);
      config.setConnectionTimeout(settings.connectionTimeoutMs());
      config.setValidationTimeout(Math.min(3000L, settings.connectionTimeoutMs()));
      config.setInitializationFailTimeout(-1L);
      config.setPoolName("SkyXPets");
      config.setRegisterMbeans(false);
      this.dataSource = new HikariDataSource(config);
   }

   public Connection connection() throws SQLException {
      return this.dataSource.getConnection();
   }

   public DataSource dataSource() {
      return this.dataSource;
   }

   public Logger logger() {
      return this.logger;
   }

   @Override
   public void close() {
      this.dataSource.close();
   }
}
