CREATE TABLE perfis_financeiros (
    id CHAR(36) PRIMARY KEY,
    criado_em TIMESTAMP NOT NULL,
    atualizado_em TIMESTAMP NOT NULL,
    criado_por VARCHAR(255) NOT NULL,
    excluido BIT NOT NULL,
    nome VARCHAR(255) NOT NULL,
    padrao BIT NOT NULL,
    usuario_id CHAR(36) NOT NULL,
    CONSTRAINT fk_perfis_financeiros_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios(id)
);

ALTER TABLE contas
    ADD COLUMN perfil_financeiro_id CHAR(36) NULL,
    ADD CONSTRAINT fk_contas_perfil_financeiro
        FOREIGN KEY (perfil_financeiro_id) REFERENCES perfis_financeiros(id);

ALTER TABLE categorias
    ADD COLUMN perfil_financeiro_id CHAR(36) NULL,
    ADD CONSTRAINT fk_categorias_perfil_financeiro
        FOREIGN KEY (perfil_financeiro_id) REFERENCES perfis_financeiros(id);

ALTER TABLE transacoes
    ADD COLUMN perfil_financeiro_id CHAR(36) NULL,
    ADD CONSTRAINT fk_transacoes_perfil_financeiro
        FOREIGN KEY (perfil_financeiro_id) REFERENCES perfis_financeiros(id);

CREATE INDEX idx_perfis_financeiros_usuario ON perfis_financeiros(usuario_id);
CREATE INDEX idx_contas_perfil_financeiro ON contas(perfil_financeiro_id);
CREATE INDEX idx_categorias_perfil_financeiro ON categorias(perfil_financeiro_id);
CREATE INDEX idx_transacoes_perfil_financeiro ON transacoes(perfil_financeiro_id);
