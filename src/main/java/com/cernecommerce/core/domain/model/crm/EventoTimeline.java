package com.cernecommerce.core.domain.model.crm;

import com.cernecommerce.core.domain.model.cashback.CashbackEntry;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Locale;

/**
 * Um evento da linha do tempo do cliente ({@code GET /crm/customers/{id}/timeline}, fatia B), do mais recente ao
 * mais antigo. O banco devolve a {@link Linha} crua; o título é montado aqui.
 *
 * @param id     opaco e único na linha do tempo: {@code TIPO:chave}
 * @param autor  quem fez; nulo em pedido (o pedido não guarda o operador) e em mensagem automática
 */
public record EventoTimeline(String id, Tipo tipo, Instant em, String titulo, BigDecimal valor, Long orderId,
        String orderNumber, String autor) {

    public enum Tipo {
        PEDIDO, FIADO_PAGAMENTO, CASHBACK, NOTA, ATENCAO, MENSAGEM
    }

    /** Uma página da linha do tempo; {@code proximoCursor} nulo na última. */
    public record Pagina(List<EventoTimeline> itens, String proximoCursor) {

        public Pagina {
            itens = List.copyOf(itens);
        }
    }

    /**
     * Linha crua de uma das fontes. Os textos dependem do tipo:
     * <ul>
     *   <li>PEDIDO: canal, status;</li>
     *   <li>FIADO_PAGAMENTO: forma de pagamento (nula quando o pagamento misturou formas);</li>
     *   <li>CASHBACK: tipo do lançamento ({@code CashbackEntryType}), motivo do sistema; {@code quantidade} = lançamentos somados;</li>
     *   <li>NOTA: o texto;</li>
     *   <li>ATENCAO: nível, motivo, descrição (na remoção, o motivo da remoção); {@code chave} negativa = remoção;</li>
     *   <li>MENSAGEM: nome da automação, canal; {@code chave} negativa = contato: oportunidade, canal.</li>
     * </ul>
     */
    public record Linha(Tipo tipo, Instant em, long chave, BigDecimal valor, Long orderId, String orderNumber,
            String autor, String texto1, String texto2, String texto3, Long quantidade) {
    }

    static final int TAMANHO_TITULO = 140;

    /**
     * @param verDescricaoAtencao só quem gerencia a atenção (V231) vê a descrição e o motivo da remoção
     */
    public static EventoTimeline de(Linha l, boolean verDescricaoAtencao) {
        return new EventoTimeline(l.tipo().name() + ":" + l.chave(), l.tipo(), l.em(),
                titulo(l, verDescricaoAtencao), l.valor(), l.orderId(), l.orderNumber(), l.autor());
    }

    static String titulo(Linha l, boolean verDescricaoAtencao) {
        return switch (l.tipo()) {
            case PEDIDO -> "Pedido" + (l.orderNumber() == null ? "" : " " + l.orderNumber())
                    + (l.texto1() == null ? "" : " · " + canal(l.texto1()));
            case FIADO_PAGAMENTO -> "Pagou marcados" + (l.texto1() == null ? "" : " · " + rotulo(l.texto1()));
            case CASHBACK -> cashback(l);
            case NOTA -> cortar(l.texto1());
            case ATENCAO -> atencao(l, verDescricaoAtencao);
            case MENSAGEM -> l.chave() < 0 ? contato(l) : "Mensagem enviada" + (l.texto1() == null ? "" : ": " + l.texto1())
                    + (l.texto2() == null ? "" : " · " + rotulo(l.texto2()));
        };
    }

    private static String contato(Linha l) {
        // Quem vê a linha do tempo pode não poder ver o fiado.
        String assunto = l.texto1() == null || Oportunidade.FIADO_VENCIDO.codigo().equals(l.texto1()) ? ""
                : ": " + l.texto1().replace('-', ' ');
        return CanalContato.COPIADO.name().equals(l.texto2()) ? "Mensagem copiada" + assunto
                : "Mensagem enviada" + assunto + " · whatsapp";
    }

    private static String cashback(Linha l) {
        if (CashbackEntry.REASON_BIRTHDAY_GIFT.equals(l.texto2())) {
            return switch (l.texto1()) {
                case "REVERSED" -> "Presente de aniversário estornado";
                case "EXPIRED" -> "Presente de aniversário venceu";
                default -> "Ganhou presente de aniversário";
            };
        }
        String acao = l.texto1() == null ? "Cashback" : switch (l.texto1()) {
            case "EARNED" -> "Ganhou cashback";
            case "REDEEMED" -> "Usou cashback";
            case "REVERSED" -> "Cashback estornado";
            case "EXPIRED" -> "Cashback venceu";
            case "REDEMPTION_REVERSED" -> "Cashback usado devolvido";
            default -> "Cashback";
        };
        String pedido = l.orderNumber() == null ? "" : " no pedido " + l.orderNumber();
        long n = l.quantidade() == null ? 1 : l.quantidade();
        return acao + pedido + (n > 1 ? " (" + n + " itens)" : "");
    }

    private static String atencao(Linha l, boolean verDescricao) {
        String nivel = l.texto1() == null ? "" : " " + rotulo(l.texto1());
        String motivo = l.texto2() == null ? "" : " · " + rotulo(l.texto2());
        if (l.chave() < 0) {
            return "Marcação de atenção removida" + (verDescricao && l.texto3() != null
                    ? ": " + cortar(l.texto3()) : "");
        }
        return "Marcado como" + nivel + motivo + (verDescricao && l.texto3() != null
                ? ": " + cortar(l.texto3()) : "");
    }

    private static String canal(String canal) {
        return switch (canal) {
            case "BALCAO" -> "balcão";
            case "MESA" -> "mesa";
            case "MARKETPLACE" -> "app";
            default -> canal.toLowerCase(Locale.ROOT);
        };
    }

    /** {@code FRAUDE_PAGAMENTO} → "fraude pagamento". */
    private static String rotulo(String codigo) {
        return codigo.replace('_', ' ').toLowerCase(Locale.ROOT);
    }

    private static String cortar(String texto) {
        if (texto == null) {
            return "";
        }
        String limpo = texto.strip().replaceAll("\\s+", " ");
        return limpo.length() <= TAMANHO_TITULO ? limpo : limpo.substring(0, TAMANHO_TITULO - 1) + "…";
    }
}
