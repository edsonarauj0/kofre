package com.kofre.domain.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "contas")
public class Conta extends EntidadeAuditavel {

    @Column(nullable = false)
    private String nome;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TipoConta tipo;

    @Column(nullable = false)
    private String instituicao;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal saldoAtual = BigDecimal.ZERO;

    @Column(name = "limite_credito", precision = 19, scale = 2)
    private BigDecimal limiteCredito;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "perfil_financeiro_id")
    private PerfilFinanceiro perfilFinanceiro;

    /** Dia do mês em que a fatura do cartão fecha (1-31). Nulo para contas que não são cartão. */
    @Column(name = "dia_fechamento")
    private Integer diaFechamento;

    /** Dia do mês em que a fatura do cartão vence (1-31). Nulo para contas que não são cartão. */
    @Column(name = "dia_vencimento")
    private Integer diaVencimento;
}
