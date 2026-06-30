package com.kofre.domain.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "importacoes_fatura_cartao")
public class ImportacaoFaturaCartao extends EntidadeAuditavel {

    @Column(nullable = false, length = 30)
    private String referencia;

    @Column(name = "cartao_final", length = 10)
    private String cartaoFinal;

    @Column(name = "nome_arquivo", nullable = false)
    private String nomeArquivo;

    private LocalDate vencimento;

    @Column(name = "total_fatura", precision = 19, scale = 2)
    private BigDecimal totalFatura;

    @Column(name = "valor_importado_pdf", nullable = false, precision = 19, scale = 2)
    private BigDecimal valorImportadoPdf = BigDecimal.ZERO;

    @Column(name = "total_itens_importados", nullable = false)
    private Integer totalItensImportados = 0;

    @Column(name = "total_lancamentos_gerados", nullable = false)
    private Integer totalLancamentosGerados = 0;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "conta_id", nullable = false)
    private Conta conta;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "perfil_financeiro_id")
    private PerfilFinanceiro perfilFinanceiro;

    @OneToMany(mappedBy = "importacao", fetch = FetchType.LAZY, orphanRemoval = true)
    private List<ImportacaoFaturaCartaoItem> itens = new ArrayList<>();
}
