CREATE TABLE usuarios (
    id CHAR(36) PRIMARY KEY,
    criado_em TIMESTAMP NOT NULL,
    atualizado_em TIMESTAMP NOT NULL,
    criado_por VARCHAR(255) NOT NULL,
    excluido BIT NOT NULL,
    nome VARCHAR(255) NOT NULL,
    email VARCHAR(255) NOT NULL UNIQUE,
    senha VARCHAR(255) NOT NULL,
    moeda_padrao VARCHAR(10) NOT NULL,
    fuso_horario VARCHAR(60) NOT NULL,
    avatar_url VARCHAR(500) NULL,
    perfil VARCHAR(20) NOT NULL,
    ativo BIT NOT NULL
);

CREATE TABLE contas (
    id CHAR(36) PRIMARY KEY,
    criado_em TIMESTAMP NOT NULL,
    atualizado_em TIMESTAMP NOT NULL,
    criado_por VARCHAR(255) NOT NULL,
    excluido BIT NOT NULL,
    nome VARCHAR(255) NOT NULL,
    tipo VARCHAR(30) NOT NULL,
    instituicao VARCHAR(255) NOT NULL,
    saldo_atual DECIMAL(19,2) NOT NULL,
    usuario_id CHAR(36) NOT NULL,
    CONSTRAINT fk_contas_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios(id)
);

CREATE TABLE categorias (
    id CHAR(36) PRIMARY KEY,
    criado_em TIMESTAMP NOT NULL,
    atualizado_em TIMESTAMP NOT NULL,
    criado_por VARCHAR(255) NOT NULL,
    excluido BIT NOT NULL,
    nome VARCHAR(255) NOT NULL,
    cor VARCHAR(30) NOT NULL,
    icone VARCHAR(100) NOT NULL,
    usuario_id CHAR(36) NOT NULL,
    CONSTRAINT fk_categorias_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios(id)
);

CREATE TABLE transacoes (
    id CHAR(36) PRIMARY KEY,
    criado_em TIMESTAMP NOT NULL,
    atualizado_em TIMESTAMP NOT NULL,
    criado_por VARCHAR(255) NOT NULL,
    excluido BIT NOT NULL,
    descricao VARCHAR(255) NOT NULL,
    tipo VARCHAR(30) NOT NULL,
    valor DECIMAL(19,2) NOT NULL,
    data_lancamento DATE NOT NULL,
    observacao VARCHAR(500) NULL,
    conta_id CHAR(36) NOT NULL,
    categoria_id CHAR(36) NOT NULL,
    usuario_id CHAR(36) NOT NULL,
    CONSTRAINT fk_transacoes_conta FOREIGN KEY (conta_id) REFERENCES contas(id),
    CONSTRAINT fk_transacoes_categoria FOREIGN KEY (categoria_id) REFERENCES categorias(id),
    CONSTRAINT fk_transacoes_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios(id)
);

CREATE TABLE tokens_atualizacao (
    id CHAR(36) PRIMARY KEY,
    criado_em TIMESTAMP NOT NULL,
    atualizado_em TIMESTAMP NOT NULL,
    criado_por VARCHAR(255) NOT NULL,
    excluido BIT NOT NULL,
    token VARCHAR(512) NOT NULL UNIQUE,
    expira_em TIMESTAMP NOT NULL,
    revogado BIT NOT NULL,
    usuario_id CHAR(36) NOT NULL,
    CONSTRAINT fk_tokens_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios(id)
);
