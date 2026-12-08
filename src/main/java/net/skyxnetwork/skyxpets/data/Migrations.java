package net.skyxnetwork.skyxpets.data;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Arrays;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class Migrations {
   private static final List<Migrations.Migration> MIGRATIONS = List.of(
      new Migrations.Migration(1, "db/migration/V1__init.sql"), new Migrations.Migration(2, "db/migration/V2__transaction_action_unique.sql")
   );
   private static final String LOCK_NAME = "skyxpets:migrate";

   private Migrations() {
   }

   public static int run(Database database, Logger logger) throws SQLException {
      try (
         Connection connection = database.connection();
         PreparedStatement lockStatement = connection.prepareStatement("SELECT GET_LOCK(?, 30)");
      ) {
         lockStatement.setString(1, "skyxpets:migrate");

         try (ResultSet resultSet = lockStatement.executeQuery()) {
            if (!resultSet.next() || resultSet.getInt(1) != 1) {
               throw new SQLException("Could not acquire the migration lock");
            }
         }

         try {
            try (Statement statement = connection.createStatement()) {
               statement.execute(
                  "CREATE TABLE IF NOT EXISTS skyx_schema (\n    version INT NOT NULL\n) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci\n"
               );
            }

            int current = currentVersion(connection);

            for (Migrations.Migration migration : MIGRATIONS) {
               if (migration.version() > current) {
                  logger.info("Applying database migration " + migration.version());

                  for (String sql : readStatements(migration.resource())) {
                     try (Statement statement = connection.createStatement()) {
                        statement.execute(sql);
                     }
                  }

                  try (PreparedStatement update = connection.prepareStatement("UPDATE skyx_schema SET version=?")) {
                     update.setInt(1, migration.version());
                     if (update.executeUpdate() == 0) {
                        try (PreparedStatement insert = connection.prepareStatement("INSERT INTO skyx_schema(version) VALUES (?)")) {
                           insert.setInt(1, migration.version());
                           insert.executeUpdate();
                        }
                     }
                  }

                  current = migration.version();
               }
            }

            return current;
         } finally {
            try (PreparedStatement release = connection.prepareStatement("SELECT RELEASE_LOCK(?)")) {
               release.setString(1, "skyxpets:migrate");
               release.executeQuery();
            } catch (SQLException exception) {
               logger.log(Level.WARNING, "Could not release the migration lock", exception);
            }
         }
      }
   }

   private static int currentVersion(Connection connection) throws SQLException {
      try (
         Statement statement = connection.createStatement();
         ResultSet resultSet = statement.executeQuery("SELECT version FROM skyx_schema LIMIT 1");
      ) {
         if (resultSet.next()) {
            return resultSet.getInt(1);
         }
      }

      try (Statement statement = connection.createStatement()) {
         statement.executeUpdate("INSERT INTO skyx_schema(version) VALUES (0)");
      }

      return 0;
   }

   private static List<String> readStatements(String resource) throws SQLException {
      InputStream stream = Migrations.class.getClassLoader().getResourceAsStream(resource);
      if (stream == null) {
         throw new SQLException("Missing migration resource " + resource);
      }

      try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
         StringBuilder builder = new StringBuilder();

         String line;
         while ((line = reader.readLine()) != null) {
            String trimmed = line.trim();
            if (!trimmed.startsWith("--") && !trimmed.isEmpty()) {
               builder.append(line).append('\n');
            }
         }

         String[] parts = builder.toString().split(";");
         return Arrays.stream(parts).map(String::trim).filter(part -> !part.isEmpty()).toList();
      } catch (IOException exception) {
         throw new SQLException("Could not read migration " + resource, exception);
      }
   }

   private record Migration(int version, String resource) {
   }
}
