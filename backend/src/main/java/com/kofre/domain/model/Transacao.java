package com.kofre.domain.model;

import jakarta.persistence.Column;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.util.ArrayList;
import java.util.List;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Getter
@Setter
@Entity
@Table(name = "transacoes")
public class Transacao extends EntidadeAuditavel {

    @Column(nullable = false)
    private String descricao;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TipoTransacao tipo;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal valor;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal valorOriginal;

    @Column(nullable = false)
    private LocalDate dataLancamento;

    private String observacao;

    @Column(nullable = false)
    private Boolean recorrente = false;

    /** Meio de pagamento utilizado: DEBITO, CREDITO, BOLETO ou PIX */
    @Column(name = "meio_pagamento", length = 20)
    private String meioPagamento;

    @Enumerated(EnumType.STRING)
    @Column(name = "status_pagamento", nullable = false, length = 20)
    private StatusPagamentoTransacao statusPagamento = StatusPagamentoTransacao.PAGO;

    @Column(name = "data_vencimento")
    private LocalDate dataVencimento;

    @Column(name = "dia_recorrencia_mensal")
    private Integer diaRecorrenciaMensal;

    @Column(name = "data_agendamento_pagamento")
    private LocalDate dataAgendamentoPagamento;

    @Column(name = "data_pagamento")
    private LocalDate dataPagamento;

    @Column(nullable = false)
    private Boolean compartilhada = false;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(length = 36)
    private UUID grupoCompartilhamentoId;

    @Column(nullable = false)
    private Boolean parcelada = false;

    private Integer parcelaNumero;

    private Integer parcelaTotal;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(length = 36)
    private UUID grupoParcelamentoId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "conta_id", nullable = false)
    private Conta conta;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "conta_pagamento_id")
    private Conta contaPagamento;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "categoria_id", nullable = false)
    private Categoria categoria;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "perfil_financeiro_id")
    private PerfilFinanceiro perfilFinanceiro;

    @OneToMany(mappedBy = "transacao", fetch = FetchType.LAZY, cascade = CascadeType.ALL, orphanRemoval = true)
    private List<TransacaoDivisao> divisoes = new ArrayList<>();
}
