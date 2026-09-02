package com.kofre.domain.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.kofre.domain.model.Categoria;
import com.kofre.domain.model.Conta;
import com.kofre.domain.model.PerfilFinanceiro;
import com.kofre.domain.model.StatusPagamentoTransacao;
import com.kofre.domain.model.TipoCategoria;
import com.kofre.domain.model.TipoConta;
import com.kofre.domain.model.TipoTransacao;
import com.kofre.domain.model.Transacao;
import com.kofre.domain.model.Usuario;
import com.kofre.domain.repository.CategoriaRepository;
import com.kofre.domain.repository.ContaRepository;
import com.kofre.domain.repository.TransacaoRepository;
import com.kofre.domain.repository.UsuarioRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class TransacaoServiceTest {

    @Mock
    private TransacaoRepository transacaoRepository;

    @Mock
    private ContaRepository contaRepository;

    @Mock
    private CategoriaRepository categoriaRepository;

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private TelegramFinancialSnapshotService telegramFinancialSnapshotService;

    @Mock
    private PerfilFinanceiroService perfilFinanceiroService;

    private TransacaoService transacaoService;
    private SaldoTransacaoCalculator saldoTransacaoCalculator;

    @BeforeEach
    void setUp() {
        saldoTransacaoCalculator = new SaldoTransacaoCalculator();
        transacaoService = new TransacaoService(
                transacaoRepository,
                contaRepository,
                categoriaRepository,
                usuarioRepository,
                telegramFinancialSnapshotService,
                perfilFinanceiroService,
                saldoTransacaoCalculator);
    }

    @Test
    void criarParcelamentoImportadoDeveGerarParcelasRestantesComMesmoGrupo() {
        UUID usuarioId = UUID.randomUUID();
        UUID perfilId = UUID.randomUUID();
        UUID contaId = UUID.randomUUID();
        UUID categoriaId = UUID.randomUUID();

        Usuario usuario = new Usuario();
        usuario.setId(usuarioId);

        PerfilFinanceiro perfilFinanceiro = new PerfilFinanceiro();
        perfilFinanceiro.setId(perfilId);
        perfilFinanceiro.setNome("Principal");

        Conta conta = new Conta();
        conta.setId(contaId);
        conta.setTipo(TipoConta.CARTAO_CREDITO);
        conta.setSaldoAtual(new BigDecimal("5000.00"));

        Categoria categoria = new Categoria();
        categoria.setId(categoriaId);
        categoria.setTipo(TipoCategoria.DESPESA);
        categoria.setNome("Compras");

        when(usuarioRepository.findById(usuarioId)).thenReturn(Optional.of(usuario));
        when(perfilFinanceiroService.resolver(usuarioId, null)).thenReturn(perfilFinanceiro);
        when(contaRepository.findByIdAndUsuarioIdAndPerfilFinanceiroIdAndExcluidoFalse(
                contaId,
                usuarioId,
                perfilId)).thenReturn(Optional.of(conta));
        when(categoriaRepository.findByIdAndUsuarioIdAndPerfilFinanceiroIdAndExcluidoFalse(
                categoriaId,
                usuarioId,
                perfilId)).thenReturn(Optional.of(categoria));
        when(transacaoRepository.save(any(Transacao.class))).thenAnswer(invocation -> {
            Transacao transacao = invocation.getArgument(0);
            if (transacao.getId() == null) {
                transacao.setId(UUID.randomUUID());
            }
            return transacao;
        });

        List<Transacao> criadas = transacaoService.criarParcelamentoImportado(
                usuarioId,
                null,
                contaId.toString(),
                categoriaId.toString(),
                "Notebook Gamer",
                new BigDecimal("250.00"),
                LocalDate.of(2026, 6, 12),
                LocalDate.of(2026, 6, 28),
                "Importado da fatura",
                "CREDITO",
                2,
                4,
                null);

        assertThat(criadas).hasSize(3);
        assertThat(criadas)
                .extracting(Transacao::getParcelaNumero)
                .containsExactly(2, 3, 4);
        assertThat(criadas)
                .extracting(Transacao::getParcelaTotal)
                .containsOnly(4);
        assertThat(criadas)
                .extracting(Transacao::getDataLancamento)
                .containsExactly(
                        LocalDate.of(2026, 6, 12),
                        LocalDate.of(2026, 7, 12),
                        LocalDate.of(2026, 8, 12));
        assertThat(criadas)
                .extracting(Transacao::getValor)
                .containsOnly(new BigDecimal("250.00"));
        assertThat(criadas)
                .extracting(Transacao::getValorOriginal)
                .containsOnly(new BigDecimal("1000.00"));
        assertThat(criadas)
                .extracting(Transacao::getTipo)
                .containsOnly(TipoTransacao.DESPESA);
        assertThat(criadas)
                .extracting(Transacao::getParcelada)
                .containsOnly(true);
        assertThat(criadas)
                .extracting(Transacao::getGrupoParcelamentoId)
                .doesNotContainNull()
                .hasSize(3);
        assertThat(criadas.get(0).getGrupoParcelamentoId())
                .isEqualTo(criadas.get(1).getGrupoParcelamentoId())
                .isEqualTo(criadas.get(2).getGrupoParcelamentoId());
        assertThat(conta.getSaldoAtual()).isEqualByComparingTo("4250.00");

        verify(transacaoRepository, times(3)).save(any(Transacao.class));
        verify(telegramFinancialSnapshotService).sincronizarUsuario(usuarioId);
    }

    @Test
    void criarDespesaPendenteEmContaComumNaoDeveAlterarSaldo() {
        UUID usuarioId = UUID.randomUUID();
        UUID perfilId = UUID.randomUUID();
        UUID contaId = UUID.randomUUID();
        UUID categoriaId = UUID.randomUUID();

        Usuario usuario = new Usuario();
        usuario.setId(usuarioId);

        PerfilFinanceiro perfilFinanceiro = new PerfilFinanceiro();
        perfilFinanceiro.setId(perfilId);
        perfilFinanceiro.setNome("Principal");

        Conta conta = new Conta();
        conta.setId(contaId);
        conta.setTipo(TipoConta.CORRENTE);
        conta.setSaldoAtual(new BigDecimal("1000.00"));

        Categoria categoria = new Categoria();
        categoria.setId(categoriaId);
        categoria.setTipo(TipoCategoria.DESPESA);
        categoria.setNome("Moradia");

        when(usuarioRepository.findById(usuarioId)).thenReturn(Optional.of(usuario));
        when(perfilFinanceiroService.resolver(usuarioId, null)).thenReturn(perfilFinanceiro);
        when(contaRepository.findByIdAndUsuarioIdAndPerfilFinanceiroIdAndExcluidoFalse(
                contaId,
                usuarioId,
                perfilId)).thenReturn(Optional.of(conta));
        when(categoriaRepository.findByIdAndUsuarioIdAndPerfilFinanceiroIdAndExcluidoFalse(
                categoriaId,
                usuarioId,
                perfilId)).thenReturn(Optional.of(categoria));
        when(transacaoRepository.save(any(Transacao.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Transacao criada = transacaoService.criar(usuarioId, null, new com.kofre.application.dto.TransacaoDtos.TransacaoRequest(
                "Internet",
                TipoTransacao.DESPESA,
                new BigDecimal("120.00"),
                LocalDate.of(2026, 7, 10),
                null,
                false,
                "BOLETO",
                contaId.toString(),
                categoriaId.toString(),
                null,
                null,
                StatusPagamentoTransacao.PENDENTE,
                LocalDate.of(2026, 7, 15),
                null,
                null,
                null,
                null));

        assertThat(criada.getStatusPagamento()).isEqualTo(StatusPagamentoTransacao.PENDENTE);
        assertThat(conta.getSaldoAtual()).isEqualByComparingTo("1000.00");
    }

    @Test
    void criarDespesaSemStatusInformadoDeveNascerPendente() {
        UUID usuarioId = UUID.randomUUID();
        UUID perfilId = UUID.randomUUID();
        UUID contaId = UUID.randomUUID();
        UUID categoriaId = UUID.randomUUID();

        Usuario usuario = new Usuario();
        usuario.setId(usuarioId);

        PerfilFinanceiro perfilFinanceiro = new PerfilFinanceiro();
        perfilFinanceiro.setId(perfilId);
        perfilFinanceiro.setNome("Principal");

        Conta conta = new Conta();
        conta.setId(contaId);
        conta.setTipo(TipoConta.CORRENTE);
        conta.setSaldoAtual(new BigDecimal("1500.00"));

        Categoria categoria = new Categoria();
        categoria.setId(categoriaId);
        categoria.setTipo(TipoCategoria.DESPESA);
        categoria.setNome("Casa");

        when(usuarioRepository.findById(usuarioId)).thenReturn(Optional.of(usuario));
        when(perfilFinanceiroService.resolver(usuarioId, null)).thenReturn(perfilFinanceiro);
        when(contaRepository.findByIdAndUsuarioIdAndPerfilFinanceiroIdAndExcluidoFalse(
                contaId,
                usuarioId,
                perfilId)).thenReturn(Optional.of(conta));
        when(categoriaRepository.findByIdAndUsuarioIdAndPerfilFinanceiroIdAndExcluidoFalse(
                categoriaId,
                usuarioId,
                perfilId)).thenReturn(Optional.of(categoria));
        when(transacaoRepository.save(any(Transacao.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Transacao criada = transacaoService.criar(usuarioId, null, new com.kofre.application.dto.TransacaoDtos.TransacaoRequest(
                "Condominio",
                TipoTransacao.DESPESA,
                new BigDecimal("550.00"),
                LocalDate.of(2026, 7, 10),
                null,
                true,
                "BOLETO",
                contaId.toString(),
                categoriaId.toString(),
                null,
                null,
                null,
                LocalDate.of(2026, 7, 12),
                null,
                null,
                null,
                12));

        assertThat(criada.getStatusPagamento()).isEqualTo(StatusPagamentoTransacao.PENDENTE);
        assertThat(criada.getDiaRecorrenciaMensal()).isEqualTo(12);
        assertThat(criada.getDataVencimento()).isEqualTo(LocalDate.of(2026, 7, 12));
        assertThat(conta.getSaldoAtual()).isEqualByComparingTo("1500.00");
    }

    @Test
    void atualizarDespesaCartaoParaPagaDeveBaixarContaDePagamento() {
        UUID usuarioId = UUID.randomUUID();
        UUID perfilId = UUID.randomUUID();
        UUID contaCartaoId = UUID.randomUUID();
        UUID contaPagamentoId = UUID.randomUUID();
        UUID categoriaId = UUID.randomUUID();
        UUID transacaoId = UUID.randomUUID();

        PerfilFinanceiro perfilFinanceiro = new PerfilFinanceiro();
        perfilFinanceiro.setId(perfilId);
        perfilFinanceiro.setNome("Principal");

        Conta cartao = new Conta();
        cartao.setId(contaCartaoId);
        cartao.setTipo(TipoConta.CARTAO_CREDITO);
        cartao.setSaldoAtual(new BigDecimal("-250.00"));

        Conta contaPagamento = new Conta();
        contaPagamento.setId(contaPagamentoId);
        contaPagamento.setTipo(TipoConta.CORRENTE);
        contaPagamento.setSaldoAtual(new BigDecimal("800.00"));

        Categoria categoria = new Categoria();
        categoria.setId(categoriaId);
        categoria.setTipo(TipoCategoria.DESPESA);

        Transacao transacao = new Transacao();
        transacao.setId(transacaoId);
        transacao.setConta(cartao);
        transacao.setCategoria(categoria);
        transacao.setTipo(TipoTransacao.DESPESA);
        transacao.setValor(new BigDecimal("250.00"));
        transacao.setValorOriginal(new BigDecimal("250.00"));
        transacao.setDataLancamento(LocalDate.of(2026, 6, 10));
        transacao.setStatusPagamento(StatusPagamentoTransacao.PENDENTE);
        transacao.setContaPagamento(null);
        transacao.setParcelada(false);
        transacao.setCompartilhada(false);

        when(perfilFinanceiroService.resolver(usuarioId, null)).thenReturn(perfilFinanceiro);
        when(transacaoRepository.findByIdAndUsuarioIdAndPerfilFinanceiroIdAndExcluidoFalse(
                transacaoId,
                usuarioId,
                perfilId)).thenReturn(Optional.of(transacao));
        when(categoriaRepository.findByIdAndUsuarioIdAndPerfilFinanceiroIdAndExcluidoFalse(
                categoriaId,
                usuarioId,
                perfilId)).thenReturn(Optional.of(categoria));
        when(contaRepository.findByIdAndUsuarioIdAndPerfilFinanceiroIdAndExcluidoFalse(
                contaCartaoId,
                usuarioId,
                perfilId)).thenReturn(Optional.of(cartao));
        when(contaRepository.findByIdAndUsuarioIdAndPerfilFinanceiroIdAndExcluidoFalse(
                contaPagamentoId,
                usuarioId,
                perfilId)).thenReturn(Optional.of(contaPagamento));
        when(transacaoRepository.save(any(Transacao.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Transacao atualizada = transacaoService.atualizar(usuarioId, null, transacaoId, new com.kofre.application.dto.TransacaoDtos.TransacaoRequest(
                "Cartao mercado",
                TipoTransacao.DESPESA,
                new BigDecimal("250.00"),
                LocalDate.of(2026, 6, 10),
                null,
                false,
                "CREDITO",
                contaCartaoId.toString(),
                categoriaId.toString(),
                null,
                null,
                StatusPagamentoTransacao.PAGO,
                LocalDate.of(2026, 6, 25),
                null,
                LocalDate.of(2026, 6, 25),
                contaPagamentoId.toString(),
                null));

        assertThat(atualizada.getStatusPagamento()).isEqualTo(StatusPagamentoTransacao.PAGO);
        assertThat(cartao.getSaldoAtual()).isEqualByComparingTo("0.00");
        assertThat(contaPagamento.getSaldoAtual()).isEqualByComparingTo("550.00");
    }

    @Test
    void atualizarStatusPagamentoDeDespesaComumDeveBaixarContaSomenteNaQuitacao() {
        UUID usuarioId = UUID.randomUUID();
        UUID perfilId = UUID.randomUUID();
        UUID contaId = UUID.randomUUID();
        UUID categoriaId = UUID.randomUUID();
        UUID transacaoId = UUID.randomUUID();

        PerfilFinanceiro perfilFinanceiro = new PerfilFinanceiro();
        perfilFinanceiro.setId(perfilId);

        Conta conta = new Conta();
        conta.setId(contaId);
        conta.setTipo(TipoConta.CORRENTE);
        conta.setSaldoAtual(new BigDecimal("900.00"));

        Categoria categoria = new Categoria();
        categoria.setId(categoriaId);
        categoria.setTipo(TipoCategoria.DESPESA);

        Transacao transacao = new Transacao();
        transacao.setId(transacaoId);
        transacao.setConta(conta);
        transacao.setCategoria(categoria);
        transacao.setTipo(TipoTransacao.DESPESA);
        transacao.setValor(new BigDecimal("100.00"));
        transacao.setValorOriginal(new BigDecimal("100.00"));
        transacao.setDataLancamento(LocalDate.of(2026, 7, 5));
        transacao.setDataVencimento(LocalDate.of(2026, 7, 8));
        transacao.setStatusPagamento(StatusPagamentoTransacao.PENDENTE);
        transacao.setContaPagamento(null);
        transacao.setParcelada(false);
        transacao.setCompartilhada(false);

        when(perfilFinanceiroService.resolver(usuarioId, null)).thenReturn(perfilFinanceiro);
        when(transacaoRepository.findByIdAndUsuarioIdAndPerfilFinanceiroIdAndExcluidoFalse(
                transacaoId,
                usuarioId,
                perfilId)).thenReturn(Optional.of(transacao));
        when(transacaoRepository.save(any(Transacao.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Transacao atualizada = transacaoService.atualizarStatusPagamento(
                usuarioId,
                null,
                transacaoId,
                new com.kofre.application.dto.TransacaoDtos.StatusPagamentoUpdateRequest(
                        StatusPagamentoTransacao.PAGO,
                        null,
                        LocalDate.of(2026, 7, 8),
                        contaId.toString()));

        assertThat(atualizada.getStatusPagamento()).isEqualTo(StatusPagamentoTransacao.PAGO);
        assertThat(conta.getSaldoAtual()).isEqualByComparingTo("800.00");
    }
}
