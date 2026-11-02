package com.kofre.domain.service;

import com.kofre.application.dto.TransacaoDtos.TransacaoDivisaoRequest;
import com.kofre.application.dto.TransacaoDtos.StatusPagamentoUpdateRequest;
import com.kofre.application.dto.TransacaoDtos.TransacaoRequest;
import com.kofre.domain.model.Categoria;
import com.kofre.domain.model.Conta;
import com.kofre.domain.model.PerfilFinanceiro;
import com.kofre.domain.model.StatusPagamentoTransacao;
import com.kofre.domain.model.TipoCategoria;
import com.kofre.domain.model.TipoConta;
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
import java.util.Comparator;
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
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Service
@RequiredArgsConstructor
public class TransacaoService {

    private final TransacaoRepository transacaoRepository;
    private final ContaRepository contaRepository;
    private final CategoriaRepository categoriaRepository;
    private final UsuarioRepository usuarioRepository;
    private final TelegramFinancialSnapshotService telegramFinancialSnapshotService;
    private final PerfilFinanceiroService perfilFinanceiroService;
    private final SaldoTransacaoCalculator saldoTransacaoCalculator;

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
                            participante.valoresPorParcela().get(indiceParcelaAtual),
                            participante.percentual()))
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
            aplicarConfiguracaoPagamento(usuarioId, perfilFinanceiro.getId(), conta, transacaoAtual, request, dataParcela);
            aplicarImpactosSaldo(transacaoAtual);
            salvarContasAfetadas(transacaoAtual);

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
                aplicarConfiguracaoPagamento(
                        usuarioId,
                        perfilDestino.getId(),
                        contaDestino,
                        transacaoDestino,
                        request,
                        dataParcela);
                aplicarImpactosSaldo(transacaoDestino);
                salvarContasAfetadas(transacaoDestino);
                transacaoRepository.save(transacaoDestino);
            }
        }

        sincronizarResumoTelegramAposCommit(usuarioId);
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
            LocalDate dataPrimeiroVencimento,
            String observacao,
            String meioPagamento,
            int parcelaAtual,
            int totalParcelas,
            List<TransacaoDivisaoRequest> divisoes) {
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
        TransacaoRequest requestBase = new TransacaoRequest(
                descricao,
                TipoTransacao.DESPESA,
                valorParcelaNormalizado,
                dataPrimeiraParcela,
                observacao,
                false,
                meioPagamento,
                contaId,
                categoriaId,
                null,
                divisoes,
                meioPagamento != null && meioPagamento.equalsIgnoreCase("CREDITO")
                        ? StatusPagamentoTransacao.PENDENTE
                        : StatusPagamentoTransacao.PAGO,
                dataPrimeiroVencimento,
                null,
                null,
                null,
                null);
        List<ParticipanteDivisao> participantes = resolverParticipantes(usuarioId, perfilFinanceiro, requestBase);
        boolean compartilhada = participantes.size() > 1;
        List<Transacao> criadas = new ArrayList<>();

        for (int numeroParcela = parcelaAtual; numeroParcela <= quantidadeParcelas; numeroParcela++) {
            LocalDate dataParcela = dataPrimeiraParcela.plusMonths(numeroParcela - parcelaAtual);
            LocalDate vencimentoParcela = requestBase.dataVencimento() != null
                    ? requestBase.dataVencimento().plusMonths(numeroParcela - parcelaAtual)
                    : null;
            TransacaoRequest requestParcela = new TransacaoRequest(
                    descricao,
                    TipoTransacao.DESPESA,
                    valorParcelaNormalizado,
                    dataParcela,
                    observacao,
                    false,
                    meioPagamento,
                    contaId,
                    categoriaId,
                    null,
                    null,
                    requestBase.statusPagamento(),
                    vencimentoParcela,
                    null,
                    null,
                    null,
                    null);
            UUID grupoCompartilhamentoId = compartilhada ? UUID.randomUUID() : null;
            List<ParticipanteParcela> participantesDaParcela = participantes.stream()
                    .map(participante -> new ParticipanteParcela(
                            participante.nomeExibicao(),
                            participante.perfilFinanceiro(),
                            participante.valoresPorParcela().get(0),
                            participante.percentual()))
                    .filter(participante -> participante.valor().compareTo(BigDecimal.ZERO) > 0)
                    .toList();
            ParticipanteParcela participanteAtual = participantesDaParcela.stream()
                    .filter(participante -> participante.perfilFinanceiro() != null
                            && participante.perfilFinanceiro().getId().equals(perfilFinanceiro.getId()))
                    .findFirst()
                    .orElseThrow(() -> new RegraDeNegocioException("Informe a divisão do perfil atual"));

            Transacao transacao = construirTransacao(
                    usuario,
                    perfilFinanceiro,
                    conta,
                    categoria,
                    requestParcela,
                    participanteAtual.valor(),
                    dataParcela,
                    valorOriginal,
                    compartilhada,
                    grupoCompartilhamentoId,
                    quantidadeParcelas,
                    numeroParcela,
                    grupoParcelamentoId,
                    participantesDaParcela);
            aplicarConfiguracaoPagamento(usuarioId, perfilFinanceiro.getId(), conta, transacao, requestParcela, dataParcela);
            aplicarImpactosSaldo(transacao);
            salvarContasAfetadas(transacao);
            criadas.add(transacaoRepository.save(transacao));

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
                        requestParcela,
                        participante.valor(),
                        dataParcela,
                        valorOriginal,
                        compartilhada,
                        grupoCompartilhamentoId,
                        quantidadeParcelas,
                        numeroParcela,
                        grupoParcelamentoId,
                        participantesDaParcela);
                aplicarConfiguracaoPagamento(
                        usuarioId,
                        perfilDestino.getId(),
                        contaDestino,
                        transacaoDestino,
                        requestParcela,
                        dataParcela);
                aplicarImpactosSaldo(transacaoDestino);
                salvarContasAfetadas(transacaoDestino);
                transacaoRepository.save(transacaoDestino);
            }
        }

        sincronizarResumoTelegramAposCommit(usuarioId);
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
        Conta contaPagamentoAnterior = transacao.getContaPagamento();
        Categoria categoria = buscarCategoria(usuarioId, perfilFinanceiro.getId(), request.categoriaId());
        Conta contaAtualizada = buscarConta(usuarioId, perfilFinanceiro.getId(), request.contaId());

        validarCategoriaCompativel(request.tipo(), categoria);

        reverterImpactosSaldo(transacao);

        transacao.setDescricao(request.descricao());
        transacao.setTipo(request.tipo());
        transacao.setValor(request.valor());
        if (!Boolean.TRUE.equals(transacao.getParcelada()) && !Boolean.TRUE.equals(transacao.getCompartilhada())) {
            transacao.setValorOriginal(request.valor());
        }
        transacao.setDataLancamento(request.dataLancamento());
        transacao.setObservacao(request.observacao());
        transacao.setRecorrente(Boolean.TRUE.equals(request.recorrente()));
        transacao.setDiaRecorrenciaMensal(Boolean.TRUE.equals(request.recorrente()) ? request.diaRecorrenciaMensal() : null);
        transacao.setMeioPagamento(request.meioPagamento());
        transacao.setConta(contaAtualizada);
        transacao.setCategoria(categoria);
        aplicarConfiguracaoPagamento(usuarioId, perfilFinanceiro.getId(), contaAtualizada, transacao, request, request.dataLancamento());
        aplicarImpactosSaldo(transacao);
        salvarContasAfetadas(contaAnterior, contaPagamentoAnterior, transacao.getConta(), transacao.getContaPagamento());

        Transacao salva = transacaoRepository.save(transacao);
        sincronizarResumoTelegramAposCommit(usuarioId);
        return salva;
    }

    @Transactional
    public Transacao atualizarStatusPagamento(
            UUID usuarioId,
            String perfilId,
            UUID transacaoId,
            StatusPagamentoUpdateRequest request) {
        PerfilFinanceiro perfilFinanceiro = perfilFinanceiroService.resolver(usuarioId, perfilId);
        Transacao transacao = transacaoRepository.findByIdAndUsuarioIdAndPerfilFinanceiroIdAndExcluidoFalse(
                        transacaoId,
                        usuarioId,
                        perfilFinanceiro.getId())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Transação não encontrada"));

        Conta contaAnterior = transacao.getConta();
        Conta contaPagamentoAnterior = transacao.getContaPagamento();

        reverterImpactosSaldo(transacao);

        aplicarStatusPagamento(
                usuarioId,
                perfilFinanceiro.getId(),
                contaAnterior,
                transacao,
                request,
                LocalDate.now());

        aplicarImpactosSaldo(transacao);
        salvarContasAfetadas(contaAnterior, contaPagamentoAnterior, transacao.getConta(), transacao.getContaPagamento());

        Transacao salva = transacaoRepository.save(transacao);
        sincronizarResumoTelegramAposCommit(usuarioId);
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

            reverterImpactosSaldo(item);
            salvarContasAfetadas(item);
            item.setExcluido(true);
        }

        transacaoRepository.saveAll(transacoesParaExcluir);
        sincronizarResumoTelegramAposCommit(usuarioId);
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
                    distribuirValor(request.valor(), resolverQuantidadeParcelas(request.quantidadeParcelas())),
                    null));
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
        List<DefinicaoParticipanteDivisao> participantes = new ArrayList<>();
        boolean usaPercentual = divisoesRequest.stream().anyMatch(divisao -> divisao.percentual() != null);

        if (usaPercentual && divisoesRequest.stream().anyMatch(divisao -> divisao.percentual() == null)) {
            throw new RegraDeNegocioException("Quando usar percentuais, informe o percentual de todos os participantes");
        }
        if (!usaPercentual && divisoesRequest.stream().anyMatch(divisao -> divisao.valor() == null)) {
            throw new RegraDeNegocioException("Informe o valor de todos os participantes na divisão");
        }

        BigDecimal totalPercentual = BigDecimal.ZERO;

        for (TransacaoDivisaoRequest divisaoRequest : divisoesRequest) {
            PerfilFinanceiro perfilDestino = null;
            String nomeParticipante;
            BigDecimal valorDivisao = null;
            BigDecimal percentualDivisao = null;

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

            if (usaPercentual) {
                percentualDivisao = normalizarPercentualDivisao(divisaoRequest.percentual());
                totalPercentual = totalPercentual.add(percentualDivisao);
            } else {
                valorDivisao = normalizarValorDivisao(divisaoRequest.valor());
                totalDividido = totalDividido.add(valorDivisao);
            }

            participantes.add(new DefinicaoParticipanteDivisao(
                    nomeParticipante,
                    perfilDestino,
                    valorDivisao,
                    percentualDivisao));
        }

        if (!contemPerfilAtual) {
            throw new RegraDeNegocioException("A divisão precisa incluir a parte do perfil atual");
        }

        if (usaPercentual) {
            BigDecimal diferencaPercentual = totalPercentual.subtract(BigDecimal.valueOf(100)).abs();
            if (diferencaPercentual.compareTo(new BigDecimal("0.01")) > 0) {
                throw new RegraDeNegocioException("A soma dos percentuais precisa ser igual a 100%");
            }

            List<BigDecimal> valoresCalculados = distribuirPorPercentual(
                    request.valor(),
                    participantes.stream()
                            .map(DefinicaoParticipanteDivisao::percentual)
                            .toList());
            for (int indice = 0; indice < participantes.size(); indice++) {
                participantes.get(indice).valorDivisao = valoresCalculados.get(indice);
            }
            totalDividido = valoresCalculados.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        }

        if (totalDividido.compareTo(request.valor().setScale(2, RoundingMode.HALF_UP)) != 0) {
            throw new RegraDeNegocioException("A soma das divisões precisa ser igual ao valor total da transação");
        }

        return participantes.stream()
                .map(participante -> new ParticipanteDivisao(
                        participante.nomeExibicao(),
                        participante.perfilFinanceiro(),
                        distribuirValor(participante.valorDivisao(), resolverQuantidadeParcelas(request.quantidadeParcelas())),
                        participante.percentual()))
                .toList();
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
        boolean ehParcelada = quantidadeParcelas > 1;
        boolean ehRecorrente = !ehParcelada && Boolean.TRUE.equals(request.recorrente());
        transacao.setRecorrente(ehRecorrente);
        transacao.setDiaRecorrenciaMensal(ehRecorrente ? request.diaRecorrenciaMensal() : null);
        transacao.setMeioPagamento(request.meioPagamento());
        transacao.setCompartilhada(compartilhada);
        transacao.setGrupoCompartilhamentoId(grupoCompartilhamentoId);
        transacao.setParcelada(ehParcelada);
        transacao.setParcelaNumero(ehParcelada ? parcelaNumero : null);
        transacao.setParcelaTotal(ehParcelada ? quantidadeParcelas : null);
        transacao.setGrupoParcelamentoId(ehParcelada ? grupoParcelamentoId : null);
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
        divisao.setPercentual(participante.percentual());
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
            reverterImpactosSaldo(item);
            salvarContasAfetadas(item);
            item.setExcluido(true);
        }

        transacaoRepository.saveAll(transacoesRelacionadas);
    }

    private void aplicarConfiguracaoPagamento(
            UUID usuarioId,
            UUID perfilFinanceiroId,
            Conta contaPrincipal,
            Transacao transacao,
            TransacaoRequest request,
            LocalDate dataBasePagamento) {
        ConfiguracaoPagamento configuracao = resolverConfiguracaoPagamento(
                usuarioId,
                perfilFinanceiroId,
                contaPrincipal,
                request,
                dataBasePagamento);
        transacao.setStatusPagamento(configuracao.statusPagamento());
        transacao.setDataVencimento(configuracao.dataVencimento());
        transacao.setDataAgendamentoPagamento(configuracao.dataAgendamentoPagamento());
        transacao.setDataPagamento(configuracao.dataPagamento());
        transacao.setContaPagamento(configuracao.contaPagamento());
    }

    private void aplicarStatusPagamento(
            UUID usuarioId,
            UUID perfilFinanceiroId,
            Conta contaPrincipal,
            Transacao transacao,
            StatusPagamentoUpdateRequest request,
            LocalDate dataBasePagamento) {
        ConfiguracaoPagamento configuracao = resolverConfiguracaoPagamento(
                usuarioId,
                perfilFinanceiroId,
                contaPrincipal,
                transacao.getTipo(),
                transacao.getDataVencimento(),
                request.statusPagamento(),
                request.dataAgendamentoPagamento(),
                request.dataPagamento(),
                request.contaPagamentoId(),
                dataBasePagamento);
        transacao.setStatusPagamento(configuracao.statusPagamento());
        transacao.setDataAgendamentoPagamento(configuracao.dataAgendamentoPagamento());
        transacao.setDataPagamento(configuracao.dataPagamento());
        transacao.setContaPagamento(configuracao.contaPagamento());
    }

    private ConfiguracaoPagamento resolverConfiguracaoPagamento(
            UUID usuarioId,
            UUID perfilFinanceiroId,
            Conta contaPrincipal,
            TransacaoRequest request,
            LocalDate dataBasePagamento) {
        long mesesDeslocamento = request.dataLancamento() != null && dataBasePagamento != null
                ? java.time.temporal.ChronoUnit.MONTHS.between(
                        request.dataLancamento().withDayOfMonth(1),
                        dataBasePagamento.withDayOfMonth(1))
                : 0;
        LocalDate dataVencimentoBase = request.dataVencimento() != null
                ? request.dataVencimento().plusMonths(mesesDeslocamento)
                : null;
        LocalDate dataAgendamentoBase = request.dataAgendamentoPagamento() != null
                ? request.dataAgendamentoPagamento().plusMonths(mesesDeslocamento)
                : null;

        return resolverConfiguracaoPagamento(
                usuarioId,
                perfilFinanceiroId,
                contaPrincipal,
                request.tipo(),
                normalizarDataVencimento(dataVencimentoBase, request.diaRecorrenciaMensal(), dataBasePagamento),
                normalizarStatusPagamento(request, contaPrincipal),
                dataAgendamentoBase,
                request.dataPagamento(),
                request.contaPagamentoId(),
                dataBasePagamento);
    }

    private ConfiguracaoPagamento resolverConfiguracaoPagamento(
            UUID usuarioId,
            UUID perfilFinanceiroId,
            Conta contaPrincipal,
            TipoTransacao tipoTransacao,
            LocalDate dataVencimento,
            StatusPagamentoTransacao statusPagamento,
            LocalDate dataAgendamentoPagamento,
            LocalDate dataPagamento,
            String contaPagamentoId,
            LocalDate dataBasePagamento) {
        Conta contaPagamento = buscarContaPagamentoOpcional(usuarioId, perfilFinanceiroId, contaPagamentoId);

        if (statusPagamento == StatusPagamentoTransacao.PAGO && dataPagamento == null) {
            dataPagamento = dataBasePagamento;
        }
        if (statusPagamento == StatusPagamentoTransacao.AGENDADO && dataAgendamentoPagamento == null) {
            dataAgendamentoPagamento = dataVencimento != null ? dataVencimento : dataBasePagamento;
        }
        if (statusPagamento != StatusPagamentoTransacao.AGENDADO) {
            dataAgendamentoPagamento = statusPagamento == StatusPagamentoTransacao.PAGO
                    ? dataAgendamentoPagamento
                    : null;
        }
        if (statusPagamento != StatusPagamentoTransacao.PAGO) {
            dataPagamento = null;
        }

        if (tipoTransacao == TipoTransacao.DESPESA && contaPrincipal.getTipo() == TipoConta.CARTAO_CREDITO) {
            if (contaPagamento != null
                    && (contaPagamento.getId().equals(contaPrincipal.getId())
                    || contaPagamento.getTipo() == TipoConta.CARTAO_CREDITO)) {
                throw new RegraDeNegocioException("Use uma conta comum para quitar despesas do cartão");
            }
            if (statusPagamento == StatusPagamentoTransacao.PAGO && contaPagamento == null) {
                throw new RegraDeNegocioException("Selecione a conta que quitou a fatura para marcar esta despesa como paga");
            }
        } else if (statusPagamento == StatusPagamentoTransacao.PAGO && contaPagamento == null) {
            contaPagamento = contaPrincipal;
        }

        return new ConfiguracaoPagamento(
                statusPagamento,
                dataVencimento,
                dataAgendamentoPagamento,
                dataPagamento,
                contaPagamento);
    }

    private LocalDate normalizarDataVencimento(LocalDate dataVencimento, Integer diaRecorrenciaMensal, LocalDate dataBasePagamento) {
        if (diaRecorrenciaMensal == null) {
            return dataVencimento;
        }

        LocalDate referencia = dataVencimento != null ? dataVencimento : dataBasePagamento;
        int diaNormalizado = Math.max(1, Math.min(diaRecorrenciaMensal, referencia.lengthOfMonth()));
        return referencia.withDayOfMonth(diaNormalizado);
    }

    private StatusPagamentoTransacao normalizarStatusPagamento(TransacaoRequest request, Conta contaPrincipal) {
        if (request.tipo() == TipoTransacao.TRANSFERENCIA) {
            if (request.statusPagamento() != null && request.statusPagamento() != StatusPagamentoTransacao.PAGO) {
                throw new RegraDeNegocioException("Transferências precisam ser registradas como pagas");
            }
            return StatusPagamentoTransacao.PAGO;
        }

        if (request.statusPagamento() != null) {
            return request.statusPagamento();
        }

        if (request.tipo() == TipoTransacao.DESPESA) {
            return StatusPagamentoTransacao.PENDENTE;
        }

        return StatusPagamentoTransacao.PAGO;
    }

    private Conta buscarContaPagamentoOpcional(UUID usuarioId, UUID perfilFinanceiroId, String contaPagamentoId) {
        if (contaPagamentoId == null || contaPagamentoId.isBlank()) {
            return null;
        }
        return contaRepository.findByIdAndUsuarioIdAndPerfilFinanceiroIdAndExcluidoFalse(
                        UUID.fromString(contaPagamentoId),
                        usuarioId,
                        perfilFinanceiroId)
                .orElse(null);
    }

    private void aplicarImpactosSaldo(Transacao transacao) {
        ajustarSaldos(transacao, false);
    }

    private void reverterImpactosSaldo(Transacao transacao) {
        ajustarSaldos(transacao, true);
    }

    private void ajustarSaldos(Transacao transacao, boolean reverter) {
        Map<UUID, BigDecimal> impactos = saldoTransacaoCalculator.calcularImpactosPorConta(transacao);
        for (Map.Entry<UUID, BigDecimal> entry : impactos.entrySet()) {
            Conta conta = localizarContaAssociada(transacao, entry.getKey());
            if (conta == null) {
                continue;
            }
            BigDecimal delta = reverter ? entry.getValue().negate() : entry.getValue();
            conta.setSaldoAtual(conta.getSaldoAtual().add(delta));
        }
    }

    private Conta localizarContaAssociada(Transacao transacao, UUID contaId) {
        if (transacao.getConta() != null && contaId.equals(transacao.getConta().getId())) {
            return transacao.getConta();
        }
        if (transacao.getContaPagamento() != null && contaId.equals(transacao.getContaPagamento().getId())) {
            return transacao.getContaPagamento();
        }
        return null;
    }

    private void salvarContasAfetadas(Transacao transacao) {
        salvarContasAfetadas(transacao.getConta(), transacao.getContaPagamento());
    }

    private void salvarContasAfetadas(Conta... contas) {
        Map<UUID, Conta> contasPorId = new LinkedHashMap<>();
        for (Conta conta : contas) {
            if (conta == null || conta.getId() == null) {
                continue;
            }
            contasPorId.put(conta.getId(), conta);
        }
        if (!contasPorId.isEmpty()) {
            contaRepository.saveAll(contasPorId.values());
        }
    }

    private void sincronizarResumoTelegramAposCommit(UUID usuarioId) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            telegramFinancialSnapshotService.sincronizarUsuario(usuarioId);
            return;
        }

        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                telegramFinancialSnapshotService.sincronizarUsuario(usuarioId);
            }
        });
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

    private List<BigDecimal> distribuirPorPercentual(BigDecimal valorTotal, List<BigDecimal> percentuais) {
        long totalCentavos = valorTotal.setScale(2, RoundingMode.HALF_UP).movePointRight(2).longValueExact();
        List<CandidatoArredondamentoPercentual> candidatos = new ArrayList<>(percentuais.size());
        long totalBase = 0L;

        for (int indice = 0; indice < percentuais.size(); indice++) {
            BigDecimal percentual = percentuais.get(indice);
            BigDecimal valorBrutoCentavos = BigDecimal.valueOf(totalCentavos)
                    .multiply(percentual)
                    .divide(BigDecimal.valueOf(100), 8, RoundingMode.HALF_UP);
            long valorBase = valorBrutoCentavos.setScale(0, RoundingMode.DOWN).longValueExact();
            BigDecimal fracao = valorBrutoCentavos.subtract(BigDecimal.valueOf(valorBase));
            candidatos.add(new CandidatoArredondamentoPercentual(indice, valorBase, fracao));
            totalBase += valorBase;
        }

        long centavosRestantes = totalCentavos - totalBase;
        candidatos.sort(Comparator
                .comparing(CandidatoArredondamentoPercentual::fracao).reversed()
                .thenComparing(CandidatoArredondamentoPercentual::indice));

        long[] centavosFinais = new long[percentuais.size()];
        for (CandidatoArredondamentoPercentual candidato : candidatos) {
            centavosFinais[candidato.indice()] = candidato.valorBase();
        }
        for (int indice = 0; indice < centavosRestantes; indice++) {
            centavosFinais[candidatos.get(indice).indice()] += 1;
        }

        List<BigDecimal> valores = new ArrayList<>(percentuais.size());
        for (long centavos : centavosFinais) {
            valores.add(BigDecimal.valueOf(centavos, 2));
        }
        return valores;
    }

    private BigDecimal normalizarValorDivisao(BigDecimal valor) {
        if (valor == null || valor.compareTo(BigDecimal.ZERO) <= 0) {
            throw new RegraDeNegocioException("Cada divisão precisa ter um valor maior que zero");
        }
        return valor.setScale(2, RoundingMode.HALF_UP);
    }

    private BigDecimal normalizarPercentualDivisao(BigDecimal percentual) {
        if (percentual == null || percentual.compareTo(BigDecimal.ZERO) <= 0) {
            throw new RegraDeNegocioException("Cada divisão precisa ter um percentual maior que zero");
        }
        if (percentual.compareTo(BigDecimal.valueOf(100)) > 0) {
            throw new RegraDeNegocioException("Cada divisão precisa ter percentual menor ou igual a 100%");
        }
        return percentual.setScale(2, RoundingMode.HALF_UP);
    }

    private record ParticipanteDivisao(
            String nomeExibicao,
            PerfilFinanceiro perfilFinanceiro,
            List<BigDecimal> valoresPorParcela,
            BigDecimal percentual) {
    }

    private record ParticipanteParcela(
            String nome,
            PerfilFinanceiro perfilFinanceiro,
            BigDecimal valor,
            BigDecimal percentual) {
    }

    private record CandidatoArredondamentoPercentual(
            int indice,
            long valorBase,
            BigDecimal fracao) {
    }

    private record ConfiguracaoPagamento(
            StatusPagamentoTransacao statusPagamento,
            LocalDate dataVencimento,
            LocalDate dataAgendamentoPagamento,
            LocalDate dataPagamento,
            Conta contaPagamento) {
    }

    private static final class DefinicaoParticipanteDivisao {
        private final String nomeExibicao;
        private final PerfilFinanceiro perfilFinanceiro;
        private BigDecimal valorDivisao;
        private final BigDecimal percentual;

        private DefinicaoParticipanteDivisao(
                String nomeExibicao,
                PerfilFinanceiro perfilFinanceiro,
                BigDecimal valorDivisao,
                BigDecimal percentual) {
            this.nomeExibicao = nomeExibicao;
            this.perfilFinanceiro = perfilFinanceiro;
            this.valorDivisao = valorDivisao;
            this.percentual = percentual;
        }

        private String nomeExibicao() {
            return nomeExibicao;
        }

        private PerfilFinanceiro perfilFinanceiro() {
            return perfilFinanceiro;
        }

        private BigDecimal valorDivisao() {
            return valorDivisao;
        }

        private BigDecimal percentual() {
            return percentual;
        }
    }
}
