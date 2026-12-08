package net.skyxnetwork.skyxpets.data;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class SyncRepository {
   private final Database database;

   public SyncRepository(Database database) {
      this.database = database;
   }

   public long currentMaxEventId() throws SQLException {
      try (
         Connection connection = this.database.connection();
         PreparedStatement statement = connection.prepareStatement("SELECT COALESCE(MAX(event_id), 0) FROM skyx_sync_events");
         ResultSet resultSet = statement.executeQuery();
      ) {
         resultSet.next();
         return resultSet.getLong(1);
      }
   }

   public List<SyncEvent> poll(long afterEventId, int limit) throws SQLException {
      List<SyncEvent> events = new ArrayList<>();

      try (
         Connection connection = this.database.connection();
         PreparedStatement statement = connection.prepareStatement(
            "SELECT event_id, player_uuid, reason FROM skyx_sync_events\nWHERE event_id > ? ORDER BY event_id ASC LIMIT ?\n"
         );
      ) {
         statement.setLong(1, afterEventId);
         statement.setInt(2, limit);

         try (ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
               events.add(new SyncEvent(resultSet.getLong("event_id"), UUID.fromString(resultSet.getString("player_uuid")), resultSet.getString("reason")));
            }
         }
      }

      return events;
   }

   public void prune(int retentionDays) throws SQLException {
      try (
         Connection connection = this.database.connection();
         PreparedStatement statement = connection.prepareStatement("DELETE FROM skyx_sync_events WHERE created_at < DATE_SUB(NOW(3), INTERVAL ? DAY)\n");
      ) {
         statement.setInt(1, retentionDays);
         statement.executeUpdate();
      }
   }
}
