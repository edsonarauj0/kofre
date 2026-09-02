ALTER TABLE transacoes
    ADD COLUMN status_pagamento VARCHAR(20) NOT NULL DEFAULT 'PAGO',
    ADD COLUMN data_vencimento DATE NULL,
    ADD COLUMN data_agendamento_pagamento DATE NULL,
    ADD COLUMN data_pagamento DATE NULL,
    ADD COLUMN conta_pagamento_id CHAR(36) NULL,
    ADD CONSTRAINT fk_transacoes_conta_pagamento
        FOREIGN KEY (conta_pagamento_id) REFERENCES contas(id);
