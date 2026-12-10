package com.cernecommerce.adapter.out.persistence.repository;

import com.cernecommerce.adapter.out.persistence.entity.ProdutoTesteEntity;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ProdutoTesteJpaRepository extends JpaRepository<ProdutoTesteEntity, Long> {

    @Query("SELECT t FROM ProdutoTesteEntity t WHERE t.productId = :productId AND t.status <> 'ENCERRADO'")
    Optional<ProdutoTesteEntity> findAberto(@Param("productId") Long productId);

    @Query("SELECT t FROM ProdutoTesteEntity t WHERE t.status <> 'ENCERRADO' ORDER BY t.fimPrevistoEm, t.id")
    List<ProdutoTesteEntity> findAbertos();

    @Query("SELECT t FROM ProdutoTesteEntity t WHERE t.status = 'ENCERRADO' ORDER BY t.decididoEm DESC, t.id DESC")
    List<ProdutoTesteEntity> findEncerrados(Pageable pageable);

    @Query("SELECT COUNT(t) FROM ProdutoTesteEntity t WHERE t.status = 'ENCERRADO'")
    long countEncerrados();

    @Query("SELECT t FROM ProdutoTesteEntity t WHERE t.productId = :productId AND t.status = 'ENCERRADO'"
            + " ORDER BY t.decididoEm DESC, t.id DESC")
    List<ProdutoTesteEntity> findHistorico(@Param("productId") Long productId);

    @Query("SELECT DISTINCT t.sku FROM ProdutoTesteEntity t WHERE t.status = 'EM_TESTE'"
            + " OR t.desativarAoZerarPendente = true")
    List<String> findSkusMonitorados();

    @Query("SELECT t FROM ProdutoTesteEntity t WHERE t.desativarAoZerarPendente = true"
            + " AND t.productId IN :productIds")
    List<ProdutoTesteEntity> findDesativarPendentes(@Param("productIds") Collection<Long> productIds);
}
