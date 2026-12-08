package net.skyxnetwork.skyxpets.data;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.UUID;

public final class LockRepository {
   private final Database database;

   public LockRepository(Database database) {
      this.database = database;
   }

   public SessionLock acquire(UUID playerId, String serverId, int leaseSeconds) throws SQLException {
      UUID token = UUID.randomUUID();

      try (Connection connection = this.database.connection()) {
         connection.setAutoCommit(false);

         try (PreparedStatement clean = connection.prepareStatement("DELETE FROM skyx_session_locks WHERE player_uuid = ? AND expires_at < NOW(3)\n")) {
            clean.setString(1, playerId.toString());
            clean.executeUpdate();

            try (PreparedStatement insert = connection.prepareStatement(
                  "INSERT IGNORE INTO skyx_session_locks\n(player_uuid, server_id, token, acquired_at, expires_at)\nVALUES (?, ?, ?, NOW(3), DATE_ADD(NOW(3), INTERVAL ? SECOND))\n"
               )) {
               insert.setString(1, playerId.toString());
               insert.setString(2, serverId);
               insert.setString(3, token.toString());
               insert.setInt(4, leaseSeconds);
               insert.executeUpdate();
            }

            try (PreparedStatement select = connection.prepareStatement(
                  "SELECT server_id, token, expires_at FROM skyx_session_locks\nWHERE player_uuid = ? FOR UPDATE\n"
               )) {
               select.setString(1, playerId.toString());

               try (ResultSet resultSet = select.executeQuery()) {
                  if (!resultSet.next()) {
                     connection.rollback();
                     return null;
                  } else {
                     String storedToken = resultSet.getString("token");
                     if (storedToken.equals(token.toString())) {
                        SessionLock lock = new SessionLock(token, resultSet.getString("server_id"), resultSet.getTimestamp("expires_at").toInstant());
                        connection.commit();
                        return lock;
                     } else {
                        connection.rollback();
                        return null;
                     }
                  }
               }
            }
         } catch (SQLException exception) {
            connection.rollback();
            throw exception;
         }
      }
   }

   public boolean heartbeat(UUID playerId, UUID token, int leaseSeconds) throws SQLException {
      try (
         Connection connection = this.database.connection();
         PreparedStatement statement = connection.prepareStatement(
            "UPDATE skyx_session_locks\nSET expires_at = DATE_ADD(NOW(3), INTERVAL ? SECOND)\nWHERE player_uuid = ? AND token = ?\n"
         );
      ) {
         statement.setInt(1, leaseSeconds);
         statement.setString(2, playerId.toString());
         statement.setString(3, token.toString());
         return statement.executeUpdate() > 0;
      }
   }

   public void release(UUID playerId, UUID token) throws SQLException {
      try (
         Connection connection = this.database.connection();
         PreparedStatement statement = connection.prepareStatement("DELETE FROM skyx_session_locks WHERE player_uuid = ? AND token = ?\n");
      ) {
         statement.setString(1, playerId.toString());
         statement.setString(2, token.toString());
         statement.executeUpdate();
      }
   }

   public boolean isHeldByOther(UUID playerId, String serverId) throws SQLException {
      try (
         Connection connection = this.database.connection();
         PreparedStatement statement = connection.prepareStatement(
            "SELECT 1 FROM skyx_session_locks\nWHERE player_uuid = ? AND server_id <> ? AND expires_at >= NOW(3)\n"
         );
      ) {
         statement.setString(1, playerId.toString());
         statement.setString(2, serverId);

         try (ResultSet resultSet = statement.executeQuery()) {
            return resultSet.next();
         }
      }
   }

   public Timestamp expiresAt(UUID playerId) throws SQLException {
      try (
         Connection connection = this.database.connection();
         PreparedStatement statement = connection.prepareStatement("SELECT expires_at FROM skyx_session_locks WHERE player_uuid = ?\n");
      ) {
         statement.setString(1, playerId.toString());

         try (ResultSet resultSet = statement.executeQuery()) {
            return resultSet.next() ? resultSet.getTimestamp("expires_at") : null;
         }
      }
   }
}
