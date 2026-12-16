package com.cernecommerce.infra.persistence;

import com.cernecommerce.core.domain.model.estoque.busca.BuscaTexto;
import org.h2.api.Trigger;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Mantém {@code product.search_document} no H2 do perfil {@code dev} (PROMPT_BACKEND_BUSCA_PRODUTOS, fatia A).
 * No Postgres quem faz isso são os triggers da V233; aqui o documento é montado por
 * {@link BuscaTexto#documento}, o espelho em Java da função {@code busca_documento}. Registrado em
 * {@code src/main/resources/db/dev/dev-schema.sql}, nas mesmas tabelas das migrations (V233 e, para os apelidos,
 * V234).
 *
 * <p>No {@code product}, só remonta quando muda um campo que entra no documento: o próprio {@code UPDATE} do
 * documento dispara o trigger de novo e, sem essa conferência, entraria em loop.</p>
 */
public class H2BuscaDocumentoTrigger implements Trigger {

    private static final List<String> CAMPOS_DO_PRODUTO = List.of("sku", "name", "brand", "category", "barcode");

    private String tabela;
    private final Map<String, Integer> coluna = new HashMap<>();

    @Override
    public void init(Connection conn, String schemaName, String triggerName, String tableName, boolean before,
            int type) throws SQLException {
        this.tabela = tableName.toLowerCase(Locale.ROOT);
        try (ResultSet rs = conn.getMetaData().getColumns(null, schemaName, tableName, null)) {
            while (rs.next()) {
                coluna.put(rs.getString("COLUMN_NAME").toLowerCase(Locale.ROOT), rs.getInt("ORDINAL_POSITION") - 1);
            }
        }
    }

    @Override
    public void fire(Connection conn, Object[] oldRow, Object[] newRow) throws SQLException {
        switch (tabela) {
            case "product" -> {
                if (oldRow == null || mudouAlgumCampo(oldRow, newRow)) {
                    refresh(conn, valor(newRow, "id"));
                }
            }
            case "product_variant" -> {
                Object antes = valor(oldRow, "product_id");
                Object depois = valor(newRow, "product_id");
                refresh(conn, antes);
                if (!Objects.equals(antes, depois)) {
                    refresh(conn, depois);
                }
            }
            case "product_attribute" -> {
                Object antes = produtoDaVariacao(conn, valor(oldRow, "variant_id"));
                Object depois = produtoDaVariacao(conn, valor(newRow, "variant_id"));
                refresh(conn, antes);
                if (!Objects.equals(antes, depois)) {
                    refresh(conn, depois);
                }
            }
            case "product_root_attribute", "product_alias" -> {
                Object antes = valor(oldRow, "product_id");
                Object depois = valor(newRow, "product_id");
                refresh(conn, antes);
                if (!Objects.equals(antes, depois)) {
                    refresh(conn, depois);
                }
            }
            default -> {
            }
        }
    }

    private boolean mudouAlgumCampo(Object[] antes, Object[] depois) {
        for (String campo : CAMPOS_DO_PRODUTO) {
            if (!Objects.equals(valor(antes, campo), valor(depois, campo))) {
                return true;
            }
        }
        return false;
    }

    private Object valor(Object[] linha, String nome) {
        if (linha == null) {
            return null;
        }
        Integer i = coluna.get(nome);
        return i == null ? null : linha[i];
    }

    private static Object produtoDaVariacao(Connection conn, Object variantId) throws SQLException {
        if (variantId == null) {
            return null;
        }
        try (PreparedStatement ps = conn.prepareStatement("SELECT product_id FROM product_variant WHERE id = ?")) {
            ps.setObject(1, variantId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getObject(1) : null;
            }
        }
    }

    /** Remonta o documento do produto; produto que já não existe (cascata de exclusão) é ignorado. */
    static void refresh(Connection conn, Object productId) throws SQLException {
        if (productId == null) {
            return;
        }
        List<String> partes = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT sku, name, brand, category, barcode FROM product WHERE id = ?")) {
            ps.setObject(1, productId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return;
                }
                for (int i = 1; i <= 5; i++) {
                    partes.add(rs.getString(i));
                }
            }
        }
        textos(conn, "SELECT attr_value FROM product_root_attribute WHERE product_id = ?", productId, partes);
        textos(conn, "SELECT v.sku, v.barcode FROM product_variant v WHERE v.product_id = ?", productId, partes);
        textos(conn, "SELECT a.attr_value FROM product_attribute a JOIN product_variant v ON v.id = a.variant_id"
                + " WHERE v.product_id = ?", productId, partes);
        textos(conn, "SELECT alias FROM product_alias WHERE product_id = ? ORDER BY id", productId, partes);
        try (PreparedStatement ps = conn.prepareStatement("UPDATE product SET search_document = ? WHERE id = ?")) {
            ps.setString(1, BuscaTexto.documento(partes));
            ps.setObject(2, productId);
            ps.executeUpdate();
        }
    }

    private static void textos(Connection conn, String sql, Object productId, List<String> partes)
            throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setObject(1, productId);
            try (ResultSet rs = ps.executeQuery()) {
                int colunas = rs.getMetaData().getColumnCount();
                while (rs.next()) {
                    for (int i = 1; i <= colunas; i++) {
                        partes.add(rs.getString(i));
                    }
                }
            }
        }
    }
}
