package com.kofre.domain.service;

import com.kofre.application.dto.TransacaoDtos.TransacaoDivisaoRequest;
import com.kofre.application.dto.TransacaoDtos.TransacaoRequest;
import com.kofre.domain.model.Categoria;
import com.kofre.domain.model.Conta;
import com.kofre.domain.model.PerfilFinanceiro;
import com.kofre.domain.model.TipoCategoria;
import com.kofre.domain.model.TipoTransacao;
import com.kofre.domain.model.Transacao;
import com.kofre.domain.model.TransacaoDivisao;
import com.kofre.domain.model.Usuario;
import com.kofre.domain.repository.CategoriaRepository;
import com.kofre.domain.repository.ContaRepository;
import com.kofre.domain.repository.TransacaoRepository;
import com.kofre.domain.repository.UsuarioRepository;
import com.kofre.interfaces.exception.RecursoNaoEncontradoException;
import com.kofre.interfaces.exception.RegraDeNegocioException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class TransacaoService {

    private final TransacaoRepository transacaoRepository;
    private final ContaRepository contaRepository;
    private final CategoriaRepository categoriaRepository;
    private final UsuarioRepository usuarioRepository;
    private final TelegramFinancialSnapshotService telegramFinancialSnapshotService;
    private final PerfilFinanceiroService perfilFinanceiroService;

    @Transactional(readOnly = true)
    public List<Transacao> listar(UUID usuarioId, String perfilId) {
        PerfilFinanceiro perfilFinanceiro = perfilFinanceiroService.resolver(usuarioId, perfilId);
        return transacaoRepository.findByUsuarioIdAndPerfilFinanceiroIdAndExcluidoFalseOrderByDataLancamentoDesc(
                usuarioId,
                perfilFinanceiro.getId());
    }

    @Transactional
    public Transacao criar(UUID usuarioId, String perfilId, TransacaoRequest request) {
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Usuário não encontrado"));
        PerfilFinanceiro perfilFinanceiro = perfilFinanceiroService.resolver(usuarioId, perfilId);
        Conta conta = buscarConta(usuarioId, perfilFinanceiro.getId(), request.contaId());
        Categoria categoria = buscarCategoria(usuarioId, perfilFinanceiro.getId(), request.categoriaId());

        validarCategoriaCompativel(request.tipo(), categoria);

        int quantidadeParcelas = resolverQuantidadeParcelas(request.quantidadeParcelas());
        validarParcelamento(request.tipo(), quantidadeParcelas);

        List<ParticipanteDivisao> participantes = resolverParticipantes(usuarioId, perfilFinanceiro, request);
        boolean compartilhada = participantes.size() > 1;
        UUID grupoParcelamentoId = quantidadeParcelas > 1 ? UUID.randomUUID() : null;
        Transacao primeiraTransacao = null;

        for (int indiceParcela = 0; indiceParcela < quantidadeParcelas; indiceParcela++) {
            final int indiceParcelaAtual = indiceParcela;
            UUID grupoCompartilhamentoId = compartilhada ? UUID.randomUUID() : null;
            LocalDate dataParcela = request.dataLancamento().plusMonths(indiceParcela);

            List<ParticipanteParcela> participantesDaParcela = participantes.stream()
                    .map(participante -> new ParticipanteParcela(
                            participante.nomeExibicao(),
                            participante.perfilFinanceiro(),
                            participante.valoresPorParcela().get(indiceParcelaAtual)))
                    .filter(participante -> participante.valor().compareTo(BigDecimal.ZERO) > 0)
                    .toList();

            ParticipanteParcela participanteAtual = participantesDaParcela.stream()
                    .filter(participante -> participante.perfilFinanceiro() != null
                            && participante.perfilFinanceiro().getId().equals(perfilFinanceiro.getId()))
                    .findFirst()
                    .orElseThrow(() -> new RegraDeNegocioException("Informe a divisão do perfil atual"));

            Transacao transacaoAtual = construirTransacao(
                    usuario,
                    perfilFinanceiro,
                    conta,
                    categoria,
                    request,
                    participanteAtual.valor(),
                    dataParcela,
                    request.valor(),
                    compartilhada,
                    grupoCompartilhamentoId,
                    quantidadeParcelas,
                    indiceParcela + 1,
                    grupoParcelamentoId,
                    participantesDaParcela);

            atualizarSaldoConta(conta, transacaoAtual.getValor(), transacaoAtual.getTipo());
            contaRepository.save(conta);

            Transacao salvaAtual = transacaoRepository.save(transacaoAtual);
            if (primeiraTransacao == null) {
                primeiraTransacao = salvaAtual;
            }

            for (ParticipanteParcela participante : participantesDaParcela) {
                PerfilFinanceiro perfilDestino = participante.perfilFinanceiro();
                if (perfilDestino == null || perfilDestino.getId().equals(perfilFinanceiro.getId())) {
                    continue;
                }

                Conta contaDestino = contaRepository
                        .findFirstByUsuarioIdAndPerfilFinanceiroIdAndExcluidoFalseOrderByNomeAsc(usuarioId, perfilDestino.getId())
                        .orElseThrow(() -> new RegraDeNegocioException(
                                "O perfil " + perfilDestino.getNome() + " precisa ter ao menos uma conta para receber divisões"));
                Categoria categoriaDestino = resolverCategoriaDestino(usuarioId, perfilDestino, categoria, usuario);

                Transacao transacaoDestino = construirTransacao(
                        usuario,
                        perfilDestino,
                        contaDestino,
                        categoriaDestino,
                        request,
                        participante.valor(),
                        dataParcela,
                        request.valor(),
                        compartilhada,
                        grupoCompartilhamentoId,
                        quantidadeParcelas,
                        indiceParcela + 1,
                        grupoParcelamentoId,
                        participantesDaParcela);

                atualizarSaldoConta(contaDestino, transacaoDestino.getValor(), transacaoDestino.getTipo());
                contaRepository.save(contaDestino);
                transacaoRepository.save(transacaoDestino);
            }
        }

        telegramFinancialSnapshotService.sincronizarUsuario(usuarioId);
        return Objects.requireNonNull(primeiraTransacao);
    }

    @Transactional
    public List<Transacao> criarParcelamentoImportado(
            UUID usuarioId,
            String perfilId,
            String contaId,
            String categoriaId,
            String descricao,
            BigDecimal valorParcela,
            LocalDate dataPrimeiraParcela,
            String observacao,
            String meioPagamento,
            int parcelaAtual,
            int totalParcelas) {
        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Usuário não encontrado"));
        PerfilFinanceiro perfilFinanceiro = perfilFinanceiroService.resolver(usuarioId, perfilId);
        Conta conta = buscarConta(usuarioId, perfilFinanceiro.getId(), contaId);
        Categoria categoria = buscarCategoria(usuarioId, perfilFinanceiro.getId(), categoriaId);

        validarCategoriaCompativel(TipoTransacao.DESPESA, categoria);

        int quantidadeParcelas = resolverQuantidadeParcelas(totalParcelas);
        validarParcelamento(TipoTransacao.DESPESA, quantidadeParcelas);

        if (valorParcela == null || valorParcela.compareTo(BigDecimal.ZERO) <= 0) {
            throw new RegraDeNegocioException("O valor da parcela precisa ser maior que zero");
        }
        if (parcelaAtual < 1 || parcelaAtual > quantidadeParcelas) {
            throw new RegraDeNegocioException("Parcela atual inválida para o parcelamento informado");
        }

        BigDecimal valorParcelaNormalizado = valorParcela.setScale(2, RoundingMode.HALF_UP);
        BigDecimal valorOriginal = valorParcelaNormalizado
                .multiply(BigDecimal.valueOf(quantidadeParcelas))
                .setScale(2, RoundingMode.HALF_UP);
        UUID grupoParcelamentoId = UUID.randomUUID();
        List<Transacao> criadas = new ArrayList<>();

        for (int numeroParcela = parcelaAtual; numeroParcela <= quantidadeParcelas; numeroParcela++) {
            LocalDate dataParcela = dataPrimeiraParcela.plusMonths(numeroParcela - parcelaAtual);
            TransacaoRequest requestParcela = new TransacaoRequest(
                    descricao,
                    TipoTransacao.DESPESA,
                    valorParcelaNormalizado,
                    dataParcela,
                    observacao,
                    meioPagamento,
                    contaId,
                    categoriaId,
                    null,
                    null);

            Transacao transacao = construirTransacao(
                    usuario,
                    perfilFinanceiro,
                    conta,
                    categoria,
                    requestParcela,
                    valorParcelaNormalizado,
                    dataParcela,
                    valorOriginal,
                    false,
                    null,
                    quantidadeParcelas,
                    numeroParcela,
                    grupoParcelamentoId,
                    List.of());

            atualizarSaldoConta(conta, transacao.getValor(), transacao.getTipo());
            contaRepository.save(conta);
            criadas.add(transacaoRepository.save(transacao));
        }

        telegramFinancialSnapshotService.sincronizarUsuario(usuarioId);
        return criadas;
    }

    @Transactional
    public Transacao atualizar(UUID usuarioId, String perfilId, UUID transacaoId, TransacaoRequest request) {
        PerfilFinanceiro perfilFinanceiro = perfilFinanceiroService.resolver(usuarioId, perfilId);
        Transacao transacao = transacaoRepository.findByIdAndUsuarioIdAndPerfilFinanceiroIdAndExcluidoFalse(
                        transacaoId,
                        usuarioId,
                        perfilFinanceiro.getId())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Transação não encontrada"));

        if (deveReconstruirEstrutura(transacao, request)) {
            excluirEstruturaRelacionada(usuarioId, transacao);
            return criar(usuarioId, perfilId, request);
        }

        Conta contaAnterior = transacao.getConta();
        Categoria categoria = buscarCategoria(usuarioId, perfilFinanceiro.getId(), request.categoriaId());
        Conta contaAtualizada = buscarConta(usuarioId, perfilFinanceiro.getId(), request.contaId());

        validarCategoriaCompativel(request.tipo(), categoria);

        reverterSaldoConta(contaAnterior, transacao.getValor(), transacao.getTipo());

        transacao.setDescricao(request.descricao());
        transacao.setTipo(request.tipo());
        transacao.setValor(request.valor());
        if (!Boolean.TRUE.equals(transacao.getParcelada()) && !Boolean.TRUE.equals(transacao.getCompartilhada())) {
            transacao.setValorOriginal(request.valor());
        }
        transacao.setDataLancamento(request.dataLancamento());
        transacao.setObservacao(request.observacao());
        transacao.setMeioPagamento(request.meioPagamento());
        transacao.setConta(contaAtualizada);
        transacao.setCategoria(categoria);

        atualizarSaldoConta(contaAtualizada, request.valor(), request.tipo());

        contaRepository.save(contaAnterior);
        if (!contaAnterior.getId().equals(contaAtualizada.getId())) {
            contaRepository.save(contaAtualizada);
        }

        Transacao salva = transacaoRepository.save(transacao);
        telegramFinancialSnapshotService.sincronizarUsuario(usuarioId);
        return salva;
    }

    @Transactional
    public void excluir(UUID usuarioId, String perfilId, UUID transacaoId) {
        PerfilFinanceiro perfilFinanceiro = perfilFinanceiroService.resolver(usuarioId, perfilId);
        Transacao transacao = transacaoRepository.findByIdAndUsuarioIdAndPerfilFinanceiroIdAndExcluidoFalse(
                        transacaoId,
                        usuarioId,
                        perfilFinanceiro.getId())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Transação não encontrada"));

        List<Transacao> transacoesParaExcluir;
        if (transacao.getGrupoCompartilhamentoId() != null) {
            transacoesParaExcluir = transacaoRepository.findByUsuarioIdAndGrupoCompartilhamentoIdAndExcluidoFalse(
                    usuarioId,
                    transacao.getGrupoCompartilhamentoId());
        } else {
            transacoesParaExcluir = List.of(transacao);
        }

        for (Transacao item : transacoesParaExcluir) {
            if (Boolean.TRUE.equals(item.getExcluido())) {
                continue;
            }

            Conta conta = item.getConta();
            reverterSaldoConta(conta, item.getValor(), item.getTipo());
            contaRepository.save(conta);
            item.setExcluido(true);
        }

        transacaoRepository.saveAll(transacoesParaExcluir);
        telegramFinancialSnapshotService.sincronizarUsuario(usuarioId);
    }

    private Conta buscarConta(UUID usuarioId, UUID perfilFinanceiroId, String contaId) {
        return contaRepository.findByIdAndUsuarioIdAndPerfilFinanceiroIdAndExcluidoFalse(
                        UUID.fromString(contaId),
                        usuarioId,
                        perfilFinanceiroId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Conta não encontrada"));
    }

    private Categoria buscarCategoria(UUID usuarioId, UUID perfilFinanceiroId, String categoriaId) {
        return categoriaRepository.findByIdAndUsuarioIdAndPerfilFinanceiroIdAndExcluidoFalse(
                        UUID.fromString(categoriaId),
                        usuarioId,
                        perfilFinanceiroId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Categoria não encontrada"));
    }

    private void validarCategoriaCompativel(TipoTransacao tipoTransacao, Categoria categoria) {
        TipoCategoria tipoEsperado = switch (tipoTransacao) {
            case DESPESA -> TipoCategoria.DESPESA;
            case RECEITA -> TipoCategoria.RECEITA;
            case TRANSFERENCIA -> TipoCategoria.TRANSFERENCIA;
        };

        if (categoria.getTipo() != tipoEsperado) {
            throw new RegraDeNegocioException("A categoria selecionada não corresponde ao tipo da transação");
        }
    }

    private int resolverQuantidadeParcelas(Integer quantidadeParcelas) {
        if (quantidadeParcelas == null || quantidadeParcelas < 1) {
            return 1;
        }
        if (quantidadeParcelas > 360) {
            throw new RegraDeNegocioException("A quantidade máxima de parcelas é 360");
        }
        return quantidadeParcelas;
    }

    private void validarParcelamento(TipoTransacao tipo, int quantidadeParcelas) {
        if (quantidadeParcelas <= 1) {
            return;
        }
        if (tipo != TipoTransacao.DESPESA) {
            throw new RegraDeNegocioException("No momento apenas despesas podem ser parceladas");
        }
    }

    private boolean deveReconstruirEstrutura(Transacao transacao, TransacaoRequest request) {
        boolean requestComParcelamento = resolverQuantidadeParcelas(request.quantidadeParcelas()) > 1;
        boolean requestComDivisao = request.divisoes() != null && !request.divisoes().isEmpty();
        return Boolean.TRUE.equals(transacao.getParcelada())
                || Boolean.TRUE.equals(transacao.getCompartilhada())
                || requestComParcelamento
                || requestComDivisao;
    }

    private List<ParticipanteDivisao> resolverParticipantes(UUID usuarioId, PerfilFinanceiro perfilAtual, TransacaoRequest request) {
        List<TransacaoDivisaoRequest> divisoesRequest = Optional.ofNullable(request.divisoes()).orElse(List.of());
        if (divisoesRequest.isEmpty()) {
            return List.of(new ParticipanteDivisao(
                    perfilAtual.getNome(),
                    perfilAtual,
                    distribuirValor(request.valor(), resolverQuantidadeParcelas(request.quantidadeParcelas()))));
        }

        if (request.tipo() == TipoTransacao.TRANSFERENCIA) {
            throw new RegraDeNegocioException("Transferências não podem ser divididas");
        }

        if (divisoesRequest.size() < 2) {
            throw new RegraDeNegocioException("Informe ao menos duas divisões para compartilhar a transação");
        }

        BigDecimal totalDividido = BigDecimal.ZERO;
        boolean contemPerfilAtual = false;
        Set<UUID> perfisInternos = new HashSet<>();
        List<ParticipanteDivisao> participantes = new ArrayList<>();

        for (TransacaoDivisaoRequest divisaoRequest : divisoesRequest) {
            if (divisaoRequest.valor() == null || divisaoRequest.valor().compareTo(BigDecimal.ZERO) <= 0) {
                throw new RegraDeNegocioException("Cada divisão precisa ter um valor maior que zero");
            }

            PerfilFinanceiro perfilDestino = null;
            String nomeParticipante;

            if (divisaoRequest.perfilId() != null && !divisaoRequest.perfilId().isBlank()) {
                UUID perfilDestinoId = UUID.fromString(divisaoRequest.perfilId());
                perfilDestino = perfilFinanceiroService.buscarPorId(usuarioId, perfilDestinoId);
                nomeParticipante = perfilDestino.getNome();

                if (!perfisInternos.add(perfilDestino.getId())) {
                    throw new RegraDeNegocioException("Não repita o mesmo perfil na divisão da transação");
                }

                if (perfilDestino.getId().equals(perfilAtual.getId())) {
                    contemPerfilAtual = true;
                }
            } else {
                nomeParticipante = Optional.ofNullable(divisaoRequest.nome()).map(String::trim).orElse("");
                if (nomeParticipante.isBlank()) {
                    throw new RegraDeNegocioException("Informe o nome de cada participante externo na divisão");
                }
            }

            totalDividido = totalDividido.add(divisaoRequest.valor());
            participantes.add(new ParticipanteDivisao(
                    nomeParticipante,
                    perfilDestino,
                    distribuirValor(divisaoRequest.valor(), resolverQuantidadeParcelas(request.quantidadeParcelas()))));
        }

        if (!contemPerfilAtual) {
            throw new RegraDeNegocioException("A divisão precisa incluir a parte do perfil atual");
        }

        if (totalDividido.compareTo(request.valor()) != 0) {
            throw new RegraDeNegocioException("A soma das divisões precisa ser igual ao valor total da transação");
        }

        return participantes;
    }

    private Categoria resolverCategoriaDestino(UUID usuarioId, PerfilFinanceiro perfilDestino, Categoria categoriaOrigem, Usuario usuario) {
        return categoriaRepository
                .findFirstByUsuarioIdAndPerfilFinanceiroIdAndNomeIgnoreCaseAndTipoAndExcluidoFalse(
                        usuarioId,
                        perfilDestino.getId(),
                        categoriaOrigem.getNome(),
                        categoriaOrigem.getTipo())
                .orElseGet(() -> {
                    Categoria categoria = new Categoria();
                    categoria.setNome(categoriaOrigem.getNome());
                    categoria.setCor(categoriaOrigem.getCor());
                    categoria.setIcone(categoriaOrigem.getIcone());
                    categoria.setTipo(categoriaOrigem.getTipo());
                    categoria.setGrupo(categoriaOrigem.getGrupo());
                    categoria.setOcultarRelatorios(categoriaOrigem.getOcultarRelatorios());
                    categoria.setTipoDespesa(categoriaOrigem.getTipoDespesa());
                    categoria.setUsuario(usuario);
                    categoria.setPerfilFinanceiro(perfilDestino);
                    return categoriaRepository.save(categoria);
                });
    }

    private Transacao construirTransacao(
            Usuario usuario,
            PerfilFinanceiro perfilFinanceiro,
            Conta conta,
            Categoria categoria,
            TransacaoRequest request,
            BigDecimal valorParcela,
            LocalDate dataParcela,
            BigDecimal valorOriginal,
            boolean compartilhada,
            UUID grupoCompartilhamentoId,
            int quantidadeParcelas,
            int parcelaNumero,
            UUID grupoParcelamentoId,
            List<ParticipanteParcela> participantesDaParcela) {
        Transacao transacao = new Transacao();
        transacao.setDescricao(request.descricao());
        transacao.setTipo(request.tipo());
        transacao.setValor(valorParcela);
        transacao.setValorOriginal(valorOriginal);
        transacao.setDataLancamento(dataParcela);
        transacao.setObservacao(request.observacao());
        transacao.setMeioPagamento(request.meioPagamento());
        transacao.setCompartilhada(compartilhada);
        transacao.setGrupoCompartilhamentoId(grupoCompartilhamentoId);
        transacao.setParcelada(quantidadeParcelas > 1);
        transacao.setParcelaNumero(quantidadeParcelas > 1 ? parcelaNumero : null);
        transacao.setParcelaTotal(quantidadeParcelas > 1 ? quantidadeParcelas : null);
        transacao.setGrupoParcelamentoId(quantidadeParcelas > 1 ? grupoParcelamentoId : null);
        transacao.setConta(conta);
        transacao.setCategoria(categoria);
        transacao.setUsuario(usuario);
        transacao.setPerfilFinanceiro(perfilFinanceiro);

        if (compartilhada) {
            List<TransacaoDivisao> divisoes = participantesDaParcela.stream()
                    .map(participante -> criarDivisao(transacao, participante))
                    .toList();
            transacao.getDivisoes().addAll(divisoes);
        }

        return transacao;
    }

    private TransacaoDivisao criarDivisao(Transacao transacao, ParticipanteParcela participante) {
        TransacaoDivisao divisao = new TransacaoDivisao();
        divisao.setNome(participante.nome());
        divisao.setValor(participante.valor());
        divisao.setPerfilFinanceiro(participante.perfilFinanceiro());
        divisao.setTransacao(transacao);
        return divisao;
    }

    private void excluirEstruturaRelacionada(UUID usuarioId, Transacao transacao) {
        List<Transacao> transacoesRelacionadas = new ArrayList<>();

        if (transacao.getGrupoParcelamentoId() != null) {
            transacoesRelacionadas.addAll(
                    transacaoRepository.findByUsuarioIdAndGrupoParcelamentoIdAndExcluidoFalse(
                            usuarioId,
                            transacao.getGrupoParcelamentoId()));
        } else if (transacao.getGrupoCompartilhamentoId() != null) {
            transacoesRelacionadas.addAll(
                    transacaoRepository.findByUsuarioIdAndGrupoCompartilhamentoIdAndExcluidoFalse(
                            usuarioId,
                            transacao.getGrupoCompartilhamentoId()));
        } else {
            transacoesRelacionadas.add(transacao);
        }

        Set<UUID> idsProcessados = new HashSet<>();
        for (Transacao item : transacoesRelacionadas) {
            if (item.getId() == null || idsProcessados.contains(item.getId()) || Boolean.TRUE.equals(item.getExcluido())) {
                continue;
            }

            idsProcessados.add(item.getId());
            Conta conta = item.getConta();
            reverterSaldoConta(conta, item.getValor(), item.getTipo());
            contaRepository.save(conta);
            item.setExcluido(true);
        }

        transacaoRepository.saveAll(transacoesRelacionadas);
    }

    private List<BigDecimal> distribuirValor(BigDecimal valor, int quantidadeParcelas) {
        long centavos = valor.movePointRight(2).longValueExact();
        long valorBase = centavos / quantidadeParcelas;
        long centavosRestantes = centavos % quantidadeParcelas;

        List<BigDecimal> distribuicao = new ArrayList<>(quantidadeParcelas);
        for (int indice = 0; indice < quantidadeParcelas; indice++) {
            long valorParcela = valorBase + (indice < centavosRestantes ? 1 : 0);
            distribuicao.add(BigDecimal.valueOf(valorParcela, 2));
        }
        return distribuicao;
    }

    private void atualizarSaldoConta(Conta conta, BigDecimal valor, TipoTransacao tipo) {
        if (tipo == TipoTransacao.RECEITA) {
            conta.setSaldoAtual(conta.getSaldoAtual().add(valor));
            return;
        }

        conta.setSaldoAtual(conta.getSaldoAtual().subtract(valor));
    }

    private void reverterSaldoConta(Conta conta, BigDecimal valor, TipoTransacao tipo) {
        if (tipo == TipoTransacao.RECEITA) {
            conta.setSaldoAtual(conta.getSaldoAtual().subtract(valor));
            return;
        }

        conta.setSaldoAtual(conta.getSaldoAtual().add(valor));
    }

    private record ParticipanteDivisao(
            String nomeExibicao,
            PerfilFinanceiro perfilFinanceiro,
            List<BigDecimal> valoresPorParcela) {
    }

    private record ParticipanteParcela(
            String nome,
            PerfilFinanceiro perfilFinanceiro,
            BigDecimal valor) {
    }
}
