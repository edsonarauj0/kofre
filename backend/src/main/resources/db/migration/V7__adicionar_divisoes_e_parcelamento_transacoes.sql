ALTER TABLE transacoes
    ADD COLUMN valor_original DECIMAL(19,2) NULL AFTER valor,
    ADD COLUMN compartilhada BIT NOT NULL DEFAULT b'0' AFTER observacao,
    ADD COLUMN grupo_compartilhamento_id CHAR(36) NULL AFTER compartilhada,
    ADD COLUMN parcelada BIT NOT NULL DEFAULT b'0' AFTER grupo_compartilhamento_id,
    ADD COLUMN parcela_numero INT NULL AFTER parcelada,
    ADD COLUMN parcela_total INT NULL AFTER parcela_numero,
    ADD COLUMN grupo_parcelamento_id CHAR(36) NULL AFTER parcela_total;

UPDATE transacoes
SET valor_original = valor
WHERE valor_original IS NULL;

ALTER TABLE transacoes
    MODIFY COLUMN valor_original DECIMAL(19,2) NOT NULL;

CREATE INDEX idx_transacoes_grupo_compartilhamento ON transacoes (grupo_compartilhamento_id);
CREATE INDEX idx_transacoes_grupo_parcelamento ON transacoes (grupo_parcelamento_id);

CREATE TABLE transacao_divisoes (
    id CHAR(36) PRIMARY KEY,
    criado_em TIMESTAMP NOT NULL,
    atualizado_em TIMESTAMP NOT NULL,
    criado_por VARCHAR(255) NOT NULL,
    excluido BIT NOT NULL,
    nome VARCHAR(255) NOT NULL,
    valor DECIMAL(19,2) NOT NULL,
    transacao_id CHAR(36) NOT NULL,
    perfil_financeiro_id CHAR(36) NULL,
    CONSTRAINT fk_transacao_divisoes_transacao FOREIGN KEY (transacao_id) REFERENCES transacoes(id),
    CONSTRAINT fk_transacao_divisoes_perfil FOREIGN KEY (perfil_financeiro_id) REFERENCES perfis_financeiros(id)
);

CREATE INDEX idx_transacao_divisoes_transacao ON transacao_divisoes (transacao_id);
