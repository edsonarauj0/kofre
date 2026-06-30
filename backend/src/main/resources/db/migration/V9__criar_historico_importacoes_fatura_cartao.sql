CREATE TABLE importacoes_fatura_cartao (
    id CHAR(36) PRIMARY KEY,
    criado_em TIMESTAMP NOT NULL,
    atualizado_em TIMESTAMP NOT NULL,
    criado_por VARCHAR(255) NOT NULL,
    excluido BIT NOT NULL,
    referencia VARCHAR(30) NOT NULL,
    cartao_final VARCHAR(10) NULL,
    nome_arquivo VARCHAR(255) NOT NULL,
    vencimento DATE NULL,
    total_fatura DECIMAL(19,2) NULL,
    valor_importado_pdf DECIMAL(19,2) NOT NULL,
    total_itens_importados INT NOT NULL,
    total_lancamentos_gerados INT NOT NULL,
    conta_id CHAR(36) NOT NULL,
    usuario_id CHAR(36) NOT NULL,
    perfil_financeiro_id CHAR(36) NULL,
    CONSTRAINT fk_importacoes_fatura_cartao_conta FOREIGN KEY (conta_id) REFERENCES contas(id),
    CONSTRAINT fk_importacoes_fatura_cartao_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios(id),
    CONSTRAINT fk_importacoes_fatura_cartao_perfil_financeiro FOREIGN KEY (perfil_financeiro_id) REFERENCES perfis_financeiros(id)
);

CREATE TABLE importacoes_fatura_cartao_itens (
    id CHAR(36) PRIMARY KEY,
    criado_em TIMESTAMP NOT NULL,
    atualizado_em TIMESTAMP NOT NULL,
    criado_por VARCHAR(255) NOT NULL,
    excluido BIT NOT NULL,
    fingerprint VARCHAR(255) NOT NULL,
    descricao VARCHAR(255) NOT NULL,
    valor DECIMAL(19,2) NOT NULL,
    data_referencia DATE NOT NULL,
    parcela_atual INT NULL,
    total_parcelas INT NULL,
    importacao_id CHAR(36) NOT NULL,
    CONSTRAINT fk_importacoes_fatura_cartao_itens_importacao FOREIGN KEY (importacao_id) REFERENCES importacoes_fatura_cartao(id)
);

CREATE INDEX idx_importacoes_fatura_cartao_conta_criado_em
    ON importacoes_fatura_cartao(conta_id, criado_em);

CREATE INDEX idx_importacoes_fatura_cartao_usuario_perfil
    ON importacoes_fatura_cartao(usuario_id, perfil_financeiro_id);

CREATE INDEX idx_importacoes_fatura_cartao_itens_fingerprint
    ON importacoes_fatura_cartao_itens(fingerprint);

CREATE INDEX idx_importacoes_fatura_cartao_itens_importacao
    ON importacoes_fatura_cartao_itens(importacao_id);
