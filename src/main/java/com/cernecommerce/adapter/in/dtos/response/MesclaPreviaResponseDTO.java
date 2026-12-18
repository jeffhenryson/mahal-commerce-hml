package com.cernecommerce.adapter.in.dtos.response;

import com.cernecommerce.core.domain.exception.crm.MesclaClientesException;
import com.cernecommerce.core.domain.model.crm.CampoMescla;
import com.cernecommerce.core.domain.model.crm.Customer;
import com.cernecommerce.core.domain.model.crm.CustomerStage;
import com.cernecommerce.core.domain.model.crm.NivelAtencao;
import com.cernecommerce.core.ports.in.MesclaClientesUseCase.Lado;
import com.cernecommerce.core.ports.in.MesclaClientesUseCase.Previa;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record MesclaPreviaResponseDTO(
        MesclaCadastroDTO destino,
        MesclaCadastroDTO origem,
        @Schema(description = "Campos que os dois têm e são diferentes: só estes pedem escolha")
        List<MesclaConflitoDTO> conflitos,
        @Schema(description = "Vazio: pode mesclar. O código é o mesmo errorCode do POST")
        List<MesclaBloqueioDTO> bloqueios,
        @Schema(description = "O fiado somado passa do limite do destino. É aviso, não bloqueio. Nulo sem "
                + "RECEIVABLE_READ", nullable = true) Boolean fiadoAcimaDoLimite) {

    public record MesclaConflitoDTO(String campo, String destino, String origem) {
    }

    public record MesclaBloqueioDTO(String codigo, String mensagem) {
    }

    @Schema(description = "Fiados, fiadoAberto e limiteCredito são nulos sem RECEIVABLE_READ; cashback e "
            + "cashbackDisponivel, sem CASHBACK_READ; atencao, sem permissão de ver a atenção")
    public record MesclaCadastroDTO(Long id, String nome, String contato, String email, String cpf, String origem,
            LocalDate dataNascimento, @Schema(nullable = true) Integer aniversarioDia,
            @Schema(nullable = true) Integer aniversarioMes, String cidade, String avatarUrl, Instant cadastradoEm, CustomerStage estagio,
            String segmento, List<String> tags, long pedidos, long comandas, long notas,
            @Schema(nullable = true) Long fiados, @Schema(nullable = true) BigDecimal fiadoAberto,
            @Schema(nullable = true) BigDecimal limiteCredito,
            @Schema(description = "Lançamentos no extrato", nullable = true) Long cashback,
            @Schema(nullable = true) BigDecimal cashbackDisponivel, @Schema(nullable = true) NivelAtencao atencao) {

        static MesclaCadastroDTO de(Lado l, boolean verFiado, boolean verCashback, boolean verAtencao) {
            Customer c = l.cliente();
            return new MesclaCadastroDTO(c.id(), c.nome(), c.contato(), c.email(), c.cpf(), c.origem(),
                    c.dataNascimento(), c.aniversario() == null ? null : c.aniversario().getDayOfMonth(),
                    c.aniversario() == null ? null : c.aniversario().getMonthValue(), c.cidade(), c.avatarUrl(), c.cadastradoEm(), c.estagio(), c.segmento(),
                    l.tags(), l.quantidades().pedidos(), l.quantidades().comandas(), l.quantidades().notas(),
                    verFiado ? l.quantidades().fiados() : null, verFiado ? l.fiadoAberto() : null,
                    verFiado ? l.limiteCredito() : null, verCashback ? l.quantidades().cashback() : null,
                    verCashback ? l.cashbackDisponivel() : null, verAtencao ? l.atencao() : null);
        }
    }

    public static MesclaPreviaResponseDTO de(Previa p, boolean verFiado, boolean verCashback, boolean verAtencao) {
        return new MesclaPreviaResponseDTO(
                MesclaCadastroDTO.de(p.destino(), verFiado, verCashback, verAtencao),
                MesclaCadastroDTO.de(p.origem(), verFiado, verCashback, verAtencao),
                p.conflitos().stream().map(c -> conflito(c, p)).toList(),
                p.bloqueios().stream().map(MesclaPreviaResponseDTO::bloqueio).toList(),
                verFiado ? p.fiadoAcimaDoLimite() : null);
    }

    private static MesclaConflitoDTO conflito(CampoMescla campo, Previa p) {
        return new MesclaConflitoDTO(campo.chave(), campo.valor(p.destino().cliente()),
                campo.valor(p.origem().cliente()));
    }

    private static MesclaBloqueioDTO bloqueio(MesclaClientesException.Motivo motivo) {
        return new MesclaBloqueioDTO(motivo.name(), motivo.mensagem());
    }
}
