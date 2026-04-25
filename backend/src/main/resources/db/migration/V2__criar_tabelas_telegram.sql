CREATE TABLE telegram_connection_tokens (
    id CHAR(36) PRIMARY KEY,
    criado_em TIMESTAMP NOT NULL,
    atualizado_em TIMESTAMP NOT NULL,
    criado_por VARCHAR(255) NOT NULL,
    excluido BIT NOT NULL,
    usuario_id CHAR(36) NOT NULL,
    token_hash VARCHAR(128) NOT NULL UNIQUE,
    expira_em TIMESTAMP NOT NULL,
    utilizado BIT NOT NULL DEFAULT FALSE,
    CONSTRAINT fk_telegram_connection_tokens_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios(id)
);

CREATE TABLE telegram_user_links (
    id CHAR(36) PRIMARY KEY,
    criado_em TIMESTAMP NOT NULL,
    atualizado_em TIMESTAMP NOT NULL,
    criado_por VARCHAR(255) NOT NULL,
    excluido BIT NOT NULL,
    usuario_id CHAR(36) NOT NULL,
    telegram_chat_id VARCHAR(100) NOT NULL,
    telegram_user_id VARCHAR(100) NOT NULL,
    ativo BIT NOT NULL DEFAULT TRUE,
    CONSTRAINT fk_telegram_user_links_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios(id)
);

CREATE INDEX idx_telegram_user_links_usuario_ativo
    ON telegram_user_links (usuario_id, ativo, excluido);

CREATE INDEX idx_telegram_user_links_telegram_ativo
    ON telegram_user_links (telegram_user_id, telegram_chat_id, ativo, excluido);

CREATE TABLE telegram_sessions (
    id CHAR(36) PRIMARY KEY,
    criado_em TIMESTAMP NOT NULL,
    atualizado_em TIMESTAMP NOT NULL,
    criado_por VARCHAR(255) NOT NULL,
    excluido BIT NOT NULL,
    usuario_id CHAR(36) NOT NULL,
    telegram_user_id VARCHAR(100) NOT NULL,
    expira_em TIMESTAMP NOT NULL,
    ativa BIT NOT NULL DEFAULT TRUE,
    CONSTRAINT fk_telegram_sessions_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios(id)
);
