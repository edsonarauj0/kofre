ALTER TABLE contas
    ADD COLUMN limite_credito DECIMAL(19,2) NULL AFTER saldo_atual;

UPDATE contas
SET limite_credito = CASE
    WHEN tipo = 'CARTAO_CREDITO' AND saldo_atual < 0 THEN ABS(saldo_atual)
    WHEN tipo = 'CARTAO_CREDITO' THEN saldo_atual
    ELSE NULL
END
WHERE limite_credito IS NULL;

ALTER TABLE transacoes
    ADD COLUMN recorrente BIT NOT NULL DEFAULT b'0' AFTER observacao;

ALTER TABLE transacao_divisoes
    ADD COLUMN percentual DECIMAL(5,2) NULL AFTER valor;
