UPDATE perfis_financeiros perfil
JOIN (
    SELECT id,
           ROW_NUMBER() OVER (
               PARTITION BY usuario_id
               ORDER BY criado_em ASC, id ASC
           ) AS ordem
    FROM perfis_financeiros
    WHERE padrao = TRUE
      AND excluido = FALSE
) duplicados ON duplicados.id = perfil.id
SET perfil.padrao = CASE
    WHEN duplicados.ordem = 1 THEN TRUE
    ELSE FALSE
END;
