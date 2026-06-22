-- Adiciona configurações de fechamento/vencimento no cartão de crédito
ALTER TABLE contas
    ADD COLUMN dia_fechamento INTEGER NULL,
    ADD COLUMN dia_vencimento INTEGER NULL;

-- Adiciona meio de pagamento na transação (DEBITO, CREDITO, BOLETO, PIX)
ALTER TABLE transacoes
    ADD COLUMN meio_pagamento VARCHAR(20) NULL;
