ALTER TABLE categorias
    ADD COLUMN tipo VARCHAR(30) NOT NULL DEFAULT 'DESPESA',
    ADD COLUMN grupo VARCHAR(255) NOT NULL DEFAULT 'Outros grupos',
    ADD COLUMN ocultar_relatorios BIT NOT NULL DEFAULT FALSE,
    ADD COLUMN tipo_despesa VARCHAR(30) NULL;

UPDATE categorias
SET tipo_despesa = 'VARIAVEL'
WHERE tipo = 'DESPESA' AND tipo_despesa IS NULL;
