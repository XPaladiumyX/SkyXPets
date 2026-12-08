package net.skyxnetwork.skyxpets.data;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public final class PlayerRepository {
   private final Database database;

   public PlayerRepository(Database database) {
      this.database = database;
   }

   public void ensurePlayer(UUID playerId, String lastName) throws SQLException {
      String sql = "INSERT INTO skyx_players (player_uuid, last_name)\nVALUES (?, ?)\nON DUPLICATE KEY UPDATE last_name = IF(? = '', last_name, ?)\n";

      try (
         Connection connection = this.database.connection();
         PreparedStatement statement = connection.prepareStatement(sql);
      ) {
         statement.setString(1, playerId.toString());
         statement.setString(2, lastName);
         statement.setString(3, lastName == null ? "" : lastName);
         statement.setString(4, lastName);
         statement.executeUpdate();
      }
   }

   public PlayerData load(UUID playerId) throws SQLException {
      try (
         Connection connection = this.database.connection();
         PreparedStatement statement = connection.prepareStatement(
            "SELECT last_name, active_pet_id, hidden, sounds_enabled, particles_enabled, row_version\nFROM skyx_players WHERE player_uuid = ?\n"
         );
      ) {
         statement.setString(1, playerId.toString());

         PlayerSettings settings;
         try (ResultSet resultSet = statement.executeQuery()) {
            if (!resultSet.next()) {
               throw new SQLException("Player row is missing for " + playerId);
            }

            settings = new PlayerSettings(
               resultSet.getString("last_name"),
               resultSet.getString("active_pet_id"),
               resultSet.getBoolean("hidden"),
               resultSet.getBoolean("sounds_enabled"),
               resultSet.getBoolean("particles_enabled"),
               resultSet.getLong("row_version")
            );
         }

         PlayerData data = new PlayerData(playerId, settings);

         try (PreparedStatement statementx = connection.prepareStatement(
               "SELECT pet_id, custom_name, color_id, level, xp, variant_id, accessory_id,\n       granted_at, revoked_at, row_version\nFROM skyx_owned_pets WHERE player_uuid = ?\n"
            )) {
            statementx.setString(1, playerId.toString());

            try (ResultSet resultSet = statementx.executeQuery()) {
               while (resultSet.next()) {
                  data.put(
                     new OwnedPet(
                        playerId,
                        resultSet.getString("pet_id"),
                        resultSet.getString("custom_name"),
                        resultSet.getString("color_id"),
                        resultSet.getInt("level"),
                        resultSet.getInt("xp"),
                        resultSet.getString("variant_id"),
                        resultSet.getString("accessory_id"),
                        instant(resultSet.getTimestamp("granted_at")),
                        instant(resultSet.getTimestamp("revoked_at")),
                        resultSet.getLong("row_version")
                     )
                  );
               }
            }
         }

         data.loaded(true);
         return data;
      }
   }

   public SaveResult saveProfile(UUID playerId, PlayerSettings settings, Collection<OwnedPet> pets) throws SQLException, StaleDataException {
      try (Connection connection = this.database.connection()) {
         connection.setAutoCommit(false);

         try {
            String settingsSql = "UPDATE skyx_players\nSET last_name = ?, active_pet_id = ?, hidden = ?, sounds_enabled = ?, particles_enabled = ?,\n    row_version = row_version + 1\nWHERE player_uuid = ? AND row_version = ?\n";

            try (PreparedStatement statement = connection.prepareStatement(settingsSql)) {
               statement.setString(1, settings.lastName());
               statement.setString(2, settings.activePetId());
               statement.setBoolean(3, settings.hidden());
               statement.setBoolean(4, settings.soundsEnabled());
               statement.setBoolean(5, settings.particlesEnabled());
               statement.setString(6, playerId.toString());
               statement.setLong(7, settings.version());
               if (statement.executeUpdate() == 0) {
                  throw new StaleDataException("Player settings changed on another server");
               }
            }

            Map<String, Long> versions = new LinkedHashMap<>();
            String petSql = "UPDATE skyx_owned_pets\nSET custom_name = ?, color_id = ?, level = ?, xp = ?, variant_id = ?, accessory_id = ?,\n    row_version = row_version + 1\nWHERE player_uuid = ? AND pet_id = ? AND row_version = ?\n";

            try (PreparedStatement statement = connection.prepareStatement(petSql)) {
               for (OwnedPet pet : pets) {
                  statement.setString(1, pet.customName());
                  statement.setString(2, pet.colorId());
                  statement.setInt(3, pet.level());
                  statement.setInt(4, pet.xp());
                  statement.setString(5, pet.variantId());
                  statement.setString(6, pet.accessoryId());
                  statement.setString(7, playerId.toString());
                  statement.setString(8, pet.petId());
                  statement.setLong(9, pet.version());
                  if (statement.executeUpdate() == 0) {
                     throw new StaleDataException("Pet data changed on another server: " + pet.petId());
                  }

                  versions.put(pet.petId(), pet.version() + 1L);
               }
            }

            connection.commit();
            return new SaveResult(settings.version() + 1L, versions);
         } catch (SQLException | StaleDataException exception) {
            connection.rollback();
            throw exception;
         }
      }
   }

   public long saveSettings(UUID playerId, PlayerSettings settings) throws SQLException, StaleDataException {
      String sql = "UPDATE skyx_players\nSET last_name = ?, active_pet_id = ?, hidden = ?, sounds_enabled = ?, particles_enabled = ?,\n    row_version = row_version + 1\nWHERE player_uuid = ? AND row_version = ?\n";

      try (
         Connection connection = this.database.connection();
         PreparedStatement statement = connection.prepareStatement(sql);
      ) {
         statement.setString(1, settings.lastName());
         statement.setString(2, settings.activePetId());
         statement.setBoolean(3, settings.hidden());
         statement.setBoolean(4, settings.soundsEnabled());
         statement.setBoolean(5, settings.particlesEnabled());
         statement.setString(6, playerId.toString());
         statement.setLong(7, settings.version());
         if (statement.executeUpdate() == 0) {
            throw new StaleDataException("Player settings changed on another server");
         } else {
            return settings.version() + 1L;
         }
      }
   }

   public long savePet(OwnedPet pet) throws SQLException, StaleDataException {
      String sql = "UPDATE skyx_owned_pets\nSET custom_name = ?, color_id = ?, level = ?, xp = ?, variant_id = ?, accessory_id = ?,\n    row_version = row_version + 1\nWHERE player_uuid = ? AND pet_id = ? AND row_version = ?\n";

      try (
         Connection connection = this.database.connection();
         PreparedStatement statement = connection.prepareStatement(sql);
      ) {
         statement.setString(1, pet.customName());
         statement.setString(2, pet.colorId());
         statement.setInt(3, pet.level());
         statement.setInt(4, pet.xp());
         statement.setString(5, pet.variantId());
         statement.setString(6, pet.accessoryId());
         statement.setString(7, pet.ownerId().toString());
         statement.setString(8, pet.petId());
         statement.setLong(9, pet.version());
         if (statement.executeUpdate() == 0) {
            throw new StaleDataException("Pet data changed on another server: " + pet.petId());
         } else {
            return pet.version() + 1L;
         }
      }
   }

   public Optional<ResolvedPlayer> findByName(String name) throws SQLException {
      try (
         Connection connection = this.database.connection();
         PreparedStatement statement = connection.prepareStatement(
            "SELECT player_uuid, last_name FROM skyx_players\nWHERE LOWER(last_name) = LOWER(?) LIMIT 1\n"
         );
      ) {
         statement.setString(1, name);

         try (ResultSet resultSet = statement.executeQuery()) {
            return !resultSet.next()
               ? Optional.empty()
               : Optional.of(new ResolvedPlayer(UUID.fromString(resultSet.getString("player_uuid")), resultSet.getString("last_name")));
         }
      }
   }

   public Optional<String> findName(UUID playerId) throws SQLException {
      try (
         Connection connection = this.database.connection();
         PreparedStatement statement = connection.prepareStatement("SELECT last_name FROM skyx_players WHERE player_uuid = ?\n");
      ) {
         statement.setString(1, playerId.toString());

         try (ResultSet resultSet = statement.executeQuery()) {
            return resultSet.next() ? Optional.ofNullable(resultSet.getString("last_name")) : Optional.empty();
         }
      }
   }

   private static Instant instant(Timestamp timestamp) {
      return timestamp == null ? null : timestamp.toInstant();
   }
}
