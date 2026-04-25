package com.kofre.application.mapper;

import com.kofre.application.dto.TransacaoDtos;
import com.kofre.domain.model.TipoTransacao;
import com.kofre.domain.model.Transacao;
import java.math.BigDecimal;
import java.time.LocalDate;
import javax.annotation.processing.Generated;
import org.springframework.stereotype.Component;

@Generated(
    value = "org.mapstruct.ap.MappingProcessor",
    date = "2026-04-27T22:36:03-0300",
    comments = "version: 1.6.2, compiler: Eclipse JDT (IDE) 3.46.0.v20260407-0427, environment: Java 21.0.10 (Eclipse Adoptium)"
)
@Component
public class TransacaoMapperImpl implements TransacaoMapper {

    @Override
    public TransacaoDtos.TransacaoResponse toResponse(Transacao transacao) {
        if ( transacao == null ) {
            return null;
        }

        String descricao = null;
        TipoTransacao tipo = null;
        BigDecimal valor = null;
        LocalDate dataLancamento = null;
        String observacao = null;

        descricao = transacao.getDescricao();
        tipo = transacao.getTipo();
        valor = transacao.getValor();
        dataLancamento = transacao.getDataLancamento();
        observacao = transacao.getObservacao();

        String id = transacao.getId().toString();
        String contaId = transacao.getConta().getId().toString();
        String categoriaId = transacao.getCategoria().getId().toString();

        TransacaoDtos.TransacaoResponse transacaoResponse = new TransacaoDtos.TransacaoResponse( id, descricao, tipo, valor, dataLancamento, observacao, contaId, categoriaId );

        return transacaoResponse;
    }
}
