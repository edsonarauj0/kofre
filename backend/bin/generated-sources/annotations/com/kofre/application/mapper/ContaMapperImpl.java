package com.kofre.application.mapper;

import com.kofre.application.dto.ContaDtos;
import com.kofre.domain.model.Conta;
import com.kofre.domain.model.TipoConta;
import java.math.BigDecimal;
import javax.annotation.processing.Generated;
import org.springframework.stereotype.Component;

@Generated(
    value = "org.mapstruct.ap.MappingProcessor",
    date = "2026-04-27T22:36:03-0300",
    comments = "version: 1.6.2, compiler: Eclipse JDT (IDE) 3.46.0.v20260407-0427, environment: Java 21.0.10 (Eclipse Adoptium)"
)
@Component
public class ContaMapperImpl implements ContaMapper {

    @Override
    public ContaDtos.ContaResponse toResponse(Conta conta) {
        if ( conta == null ) {
            return null;
        }

        String nome = null;
        TipoConta tipo = null;
        String instituicao = null;
        BigDecimal saldoAtual = null;

        nome = conta.getNome();
        tipo = conta.getTipo();
        instituicao = conta.getInstituicao();
        saldoAtual = conta.getSaldoAtual();

        String id = conta.getId().toString();

        ContaDtos.ContaResponse contaResponse = new ContaDtos.ContaResponse( id, nome, tipo, instituicao, saldoAtual );

        return contaResponse;
    }
}
