CREATE TABLE account_setup_token (
    user_id BIGINT NOT NULL,
    token_hash BINARY(32) NOT NULL,
    expires_at DATETIME NOT NULL,

    PRIMARY KEY (user_id),
    CONSTRAINT uq_account_setup_token_hash UNIQUE (token_hash),
    CONSTRAINT fk_account_setup_token_user
        FOREIGN KEY (user_id) REFERENCES user_account (id)
        ON DELETE CASCADE
) ENGINE = InnoDB;
