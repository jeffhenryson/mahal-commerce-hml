package com.cernecommerce.core.domain.model.crm;

import com.cernecommerce.core.domain.exception.crm.InvalidCustomerFilterException;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;

/**
 * Posição na linha do tempo: o último evento já entregue. A ordem é {@code em DESC, tipo DESC, chave DESC}, então
 * a página seguinte começa no primeiro evento estritamente depois deste nessa ordem; dois eventos no mesmo
 * instante não se perdem nem se repetem.
 *
 * <p>Vai ao front como base64url de {@code instante|TIPO|chave}. É opaco: o front só devolve o que recebeu.</p>
 */
public record TimelineCursor(Instant em, EventoTimeline.Tipo tipo, long chave) {

    public static final String PARAM = "cursor";

    public static TimelineCursor de(EventoTimeline.Linha linha) {
        return new TimelineCursor(linha.em(), linha.tipo(), linha.chave());
    }

    public String codificar() {
        String bruto = em + "|" + tipo.name() + "|" + chave;
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bruto.getBytes(StandardCharsets.UTF_8));
    }

    /** Nulo ou vazio = do começo. Qualquer outra coisa que não seja um cursor dá {@code INVALID_FILTER}. */
    public static TimelineCursor decodificar(String cursor) {
        if (cursor == null || cursor.isBlank()) {
            return null;
        }
        try {
            String bruto = new String(Base64.getUrlDecoder().decode(cursor.trim()), StandardCharsets.UTF_8);
            String[] partes = bruto.split("\\|", -1);
            if (partes.length != 3) {
                throw new IllegalArgumentException("formato");
            }
            return new TimelineCursor(Instant.parse(partes[0]), EventoTimeline.Tipo.valueOf(partes[1]),
                    Long.parseLong(partes[2]));
        } catch (RuntimeException e) {
            throw new InvalidCustomerFilterException(PARAM, "cursor inválido; use o proximoCursor da página anterior");
        }
    }
}
