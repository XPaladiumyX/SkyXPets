package net.skyxnetwork.skyxpets.data;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class AdminRepository {
   private final Database database;

   public AdminRepository(Database database) {
      this.database = database;
   }

   public AdminResult grant(ResolvedPlayer player, String petId, String defaultVariant, String transactionKey, String actor, String serverId) throws SQLException {
      try (Connection connection = this.database.connection()) {
         connection.setAutoCommit(false);

         try {
            if (!this.insertTransaction(connection, transactionKey, "GRANT", player.uuid(), petId, actor, serverId)) {
               connection.rollback();
               return new AdminResult(true, false, true);
            }

            this.ensurePlayer(connection, player);
            boolean exists = false;
            boolean revoked = false;

            try (PreparedStatement select = connection.prepareStatement(
                  "SELECT revoked_at FROM skyx_owned_pets\nWHERE player_uuid = ? AND pet_id = ? FOR UPDATE\n"
               )) {
               select.setString(1, player.uuid().toString());
               select.setString(2, petId);

               try (ResultSet resultSet = select.executeQuery()) {
                  if (resultSet.next()) {
                     exists = true;
                     revoked = resultSet.getTimestamp("revoked_at") != null;
                  }
               }
            }

            boolean changed = false;
            if (!exists) {
               try (PreparedStatement insert = connection.prepareStatement(
                     "INSERT INTO skyx_owned_pets\n(player_uuid, pet_id, custom_name, color_id, level, xp, variant_id, accessory_id,\n granted_at, revoked_at, row_version)\nVALUES (?, ?, NULL, NULL, 1, 0, ?, NULL, NOW(3), NULL, 1)\n"
                  )) {
                  insert.setString(1, player.uuid().toString());
                  insert.setString(2, petId);
                  insert.setString(3, defaultVariant);
                  insert.executeUpdate();
               }

               changed = true;
            } else if (revoked) {
               try (PreparedStatement update = connection.prepareStatement(
                     "UPDATE skyx_owned_pets SET revoked_at = NULL, row_version = row_version + 1\nWHERE player_uuid = ? AND pet_id = ?\n"
                  )) {
                  update.setString(1, player.uuid().toString());
                  update.setString(2, petId);
                  update.executeUpdate();
               }

               changed = true;
            }

            if (changed) {
               this.insertSync(connection, player.uuid(), "GRANT", serverId);
            }

            connection.commit();
            return new AdminResult(false, changed, true);
         } catch (SQLException exception) {
            connection.rollback();
            if (!this.isDuplicate(exception)) {
               throw exception;
            } else {
               return new AdminResult(true, false, true);
            }
         }
      }
   }

   public AdminResult revoke(ResolvedPlayer player, String petId, String transactionKey, String actor, String serverId) throws SQLException {
      try (Connection connection = this.database.connection()) {
         connection.setAutoCommit(false);

         try {
            if (!this.insertTransaction(connection, transactionKey, "REVOKE", player.uuid(), petId, actor, serverId)) {
               connection.rollback();
               return new AdminResult(true, false, true);
            }

            this.ensurePlayer(connection, player);
            boolean exists = false;
            boolean revoked = false;

            try (PreparedStatement select = connection.prepareStatement(
                  "SELECT revoked_at FROM skyx_owned_pets\nWHERE player_uuid = ? AND pet_id = ? FOR UPDATE\n"
               )) {
               select.setString(1, player.uuid().toString());
               select.setString(2, petId);

               try (ResultSet resultSet = select.executeQuery()) {
                  if (resultSet.next()) {
                     exists = true;
                     revoked = resultSet.getTimestamp("revoked_at") != null;
                  }
               }
            }

            boolean changed = false;
            if (exists && !revoked) {
               try (PreparedStatement update = connection.prepareStatement(
                     "UPDATE skyx_owned_pets SET revoked_at = NOW(3), row_version = row_version + 1\nWHERE player_uuid = ? AND pet_id = ?\n"
                  )) {
                  update.setString(1, player.uuid().toString());
                  update.setString(2, petId);
                  update.executeUpdate();
               }

               try (PreparedStatement clear = connection.prepareStatement(
                     "UPDATE skyx_players SET active_pet_id = NULL, row_version = row_version + 1\nWHERE player_uuid = ? AND active_pet_id = ?\n"
                  )) {
                  clear.setString(1, player.uuid().toString());
                  clear.setString(2, petId);
                  clear.executeUpdate();
               }

               this.insertSync(connection, player.uuid(), "REVOKE", serverId);
               changed = true;
            }

            connection.commit();
            return new AdminResult(false, changed, exists);
         } catch (SQLException exception) {
            connection.rollback();
            if (!this.isDuplicate(exception)) {
               throw exception;
            } else {
               return new AdminResult(true, false, true);
            }
         }
      }
   }

   public AdminResult setLevel(ResolvedPlayer player, String petId, int level, String actor, String serverId) throws SQLException {
      try (Connection connection = this.database.connection()) {
         connection.setAutoCommit(false);

         try (PreparedStatement update = connection.prepareStatement(
               "UPDATE skyx_owned_pets\nSET level = ?, xp = 0, row_version = row_version + 1\nWHERE player_uuid = ? AND pet_id = ? AND revoked_at IS NULL\n"
            )) {
            update.setInt(1, level);
            update.setString(2, player.uuid().toString());
            update.setString(3, petId);
            int updated = update.executeUpdate();
            if (updated > 0) {
               this.insertSync(connection, player.uuid(), "SET_LEVEL", serverId);
            }

            connection.commit();
            return new AdminResult(false, updated > 0, updated > 0);
         } catch (SQLException exception) {
            connection.rollback();
            throw exception;
         }
      }
   }

   public List<OwnedPet> list(ResolvedPlayer player) throws SQLException {
      List<OwnedPet> pets = new ArrayList<>();

      try (
         Connection connection = this.database.connection();
         PreparedStatement statement = connection.prepareStatement(
            "SELECT pet_id, custom_name, color_id, level, xp, variant_id, accessory_id,\n       granted_at, revoked_at, row_version\nFROM skyx_owned_pets WHERE player_uuid = ? ORDER BY pet_id\n"
         );
      ) {
         statement.setString(1, player.uuid().toString());

         try (ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
               Timestamp revoked = resultSet.getTimestamp("revoked_at");
               pets.add(
                  new OwnedPet(
                     player.uuid(),
                     resultSet.getString("pet_id"),
                     resultSet.getString("custom_name"),
                     resultSet.getString("color_id"),
                     resultSet.getInt("level"),
                     resultSet.getInt("xp"),
                     resultSet.getString("variant_id"),
                     resultSet.getString("accessory_id"),
                     resultSet.getTimestamp("granted_at").toInstant(),
                     revoked == null ? null : revoked.toInstant(),
                     resultSet.getLong("row_version")
                  )
               );
            }
         }
      }

      return pets;
   }

   private boolean insertTransaction(Connection connection, String transactionKey, String action, UUID playerId, String petId, String actor, String serverId) throws SQLException {
      try (PreparedStatement statement = connection.prepareStatement(
            "INSERT INTO skyx_transactions\n(transaction_key, action, player_uuid, pet_id, actor, server_id)\nVALUES (?, ?, ?, ?, ?, ?)\n"
         )) {
         statement.setString(1, transactionKey);
         statement.setString(2, action);
         statement.setString(3, playerId.toString());
         statement.setString(4, petId);
         statement.setString(5, actor);
         statement.setString(6, serverId);
         statement.executeUpdate();
         return true;
      } catch (SQLIntegrityConstraintViolationException exception) {
         if (this.isDuplicate(exception)) {
            return false;
         } else {
            throw exception;
         }
      }
   }

   private void ensurePlayer(Connection connection, ResolvedPlayer player) throws SQLException {
      try (PreparedStatement statement = connection.prepareStatement(
            "INSERT INTO skyx_players (player_uuid, last_name)\nVALUES (?, ?)\nON DUPLICATE KEY UPDATE last_name = IF(? = '', last_name, ?)\n"
         )) {
         statement.setString(1, player.uuid().toString());
         statement.setString(2, player.name());
         statement.setString(3, player.name() == null ? "" : player.name());
         statement.setString(4, player.name());
         statement.executeUpdate();
      }
   }

   private void insertSync(Connection connection, UUID playerId, String reason, String serverId) throws SQLException {
      try (PreparedStatement statement = connection.prepareStatement("INSERT INTO skyx_sync_events (player_uuid, reason, source_server) VALUES (?, ?, ?)\n")) {
         statement.setString(1, playerId.toString());
         statement.setString(2, reason);
         statement.setString(3, serverId);
         statement.executeUpdate();
      }
   }

   private boolean isDuplicate(SQLException exception) {
      return exception instanceof SQLIntegrityConstraintViolationException ? true : exception.getErrorCode() == 1062 || "23000".equals(exception.getSQLState());
   }
}
