ALTER TABLE skyx_transactions
    DROP INDEX uk_transaction,
    ADD UNIQUE KEY uk_transaction_scope (transaction_key, action, player_uuid, pet_id);
