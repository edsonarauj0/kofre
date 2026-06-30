package com.kofre.domain.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.kofre.domain.model.Categoria;
import com.kofre.domain.model.Conta;
import com.kofre.domain.model.PerfilFinanceiro;
import com.kofre.domain.model.TipoCategoria;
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

    @BeforeEach
    void setUp() {
        transacaoService = new TransacaoService(
                transacaoRepository,
                contaRepository,
                categoriaRepository,
                usuarioRepository,
                telegramFinancialSnapshotService,
                perfilFinanceiroService);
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
                "Importado da fatura",
                "CREDITO",
                2,
                4);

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
}
