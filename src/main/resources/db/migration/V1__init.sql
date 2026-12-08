CREATE TABLE IF NOT EXISTS skyx_players (
    player_uuid CHAR(36) NOT NULL,
    last_name VARCHAR(64) NULL,
    active_pet_id VARCHAR(64) NULL,
    hidden BOOLEAN NOT NULL DEFAULT FALSE,
    sounds_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    particles_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    row_version BIGINT UNSIGNED NOT NULL DEFAULT 1,
    updated_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (player_uuid)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS skyx_owned_pets (
    player_uuid CHAR(36) NOT NULL,
    pet_id VARCHAR(64) NOT NULL,
    custom_name VARCHAR(16) NULL,
    color_id VARCHAR(64) NULL,
    level SMALLINT UNSIGNED NOT NULL DEFAULT 1,
    xp INT UNSIGNED NOT NULL DEFAULT 0,
    variant_id VARCHAR(64) NULL,
    accessory_id VARCHAR(64) NULL,
    granted_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    revoked_at TIMESTAMP(3) NULL,
    row_version BIGINT UNSIGNED NOT NULL DEFAULT 1,
    updated_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (player_uuid, pet_id),
    INDEX idx_owned_player (player_uuid, revoked_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS skyx_transactions (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    transaction_key VARCHAR(128) NOT NULL,
    action VARCHAR(16) NOT NULL,
    player_uuid CHAR(36) NOT NULL,
    pet_id VARCHAR(64) NOT NULL,
    actor VARCHAR(64) NOT NULL,
    server_id VARCHAR(64) NULL,
    created_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_transaction (transaction_key),
    INDEX idx_transaction_player (player_uuid, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS skyx_session_locks (
    player_uuid CHAR(36) NOT NULL,
    server_id VARCHAR(64) NOT NULL,
    token CHAR(36) NOT NULL,
    acquired_at TIMESTAMP(3) NOT NULL,
    expires_at TIMESTAMP(3) NOT NULL,
    PRIMARY KEY (player_uuid),
    INDEX idx_lock_expires (expires_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS skyx_sync_events (
    event_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    player_uuid CHAR(36) NOT NULL,
    reason VARCHAR(32) NOT NULL,
    source_server VARCHAR(64) NOT NULL,
    created_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (event_id),
    INDEX idx_sync_player (player_uuid, event_id),
    INDEX idx_sync_created (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
