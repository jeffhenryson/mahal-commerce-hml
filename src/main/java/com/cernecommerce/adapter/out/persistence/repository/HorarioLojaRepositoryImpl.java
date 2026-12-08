package com.cernecommerce.adapter.out.persistence.repository;

import com.cernecommerce.adapter.out.persistence.entity.StoreClosedDayEntity;
import com.cernecommerce.adapter.out.persistence.entity.StoreDaySettingsEntity;
import com.cernecommerce.adapter.out.persistence.entity.StoreOpeningHoursEntity;
import com.cernecommerce.core.domain.model.loja.HorarioLoja;
import com.cernecommerce.core.ports.out.loja.HorarioLojaRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Repository
@Transactional(readOnly = true)
public class HorarioLojaRepositoryImpl implements HorarioLojaRepository {

    @PersistenceContext
    private EntityManager em;

    @Override
    public HorarioLoja carregar() {
        List<HorarioLoja.DiaSemana> semana = em
                .createQuery("SELECT h FROM StoreOpeningHoursEntity h", StoreOpeningHoursEntity.class)
                .getResultList().stream()
                .map(h -> new HorarioLoja.DiaSemana(h.getDiaSemana(), h.isAberto(), h.getAbre(), h.getFecha()))
                .toList();
        List<HorarioLoja.DiaFechado> fechados = em
                .createQuery("SELECT d FROM StoreClosedDayEntity d", StoreClosedDayEntity.class)
                .getResultList().stream()
                .map(d -> new HorarioLoja.DiaFechado(d.getDia(), d.getMotivo(), d.getCreatedBy(), d.getCreatedAt()))
                .toList();
        StoreDaySettingsEntity dia = em.find(StoreDaySettingsEntity.class, StoreDaySettingsEntity.ID);
        // Sem a linha (banco antes da V218): dia de calendário, como antes.
        return new HorarioLoja(semana, fechados, dia == null ? LocalTime.MIDNIGHT : dia.getViradaDia());
    }

    @Override
    @Transactional
    public void salvarViradaDoDia(LocalTime virada, String username) {
        StoreDaySettingsEntity e = em.find(StoreDaySettingsEntity.class, StoreDaySettingsEntity.ID);
        boolean novo = e == null;
        if (novo) {
            e = new StoreDaySettingsEntity();
            e.setId(StoreDaySettingsEntity.ID);
        }
        e.setViradaDia(virada);
        e.setUpdatedBy(username);
        e.setUpdatedAt(Instant.now());
        if (novo) {
            em.persist(e);
        }
    }

    @Override
    @Transactional
    public void salvarSemana(List<HorarioLoja.DiaSemana> semana, String username) {
        // Upsert por dia: um DELETE em massa não tira as entidades do persistence context, e o persist do mesmo
        // dia em seguida estourava com "different object with the same identifier".
        Map<Short, StoreOpeningHoursEntity> atuais = new HashMap<>();
        em.createQuery("SELECT h FROM StoreOpeningHoursEntity h", StoreOpeningHoursEntity.class)
                .getResultList().forEach(h -> atuais.put(h.getDiaSemana(), h));
        Instant agora = Instant.now();
        for (HorarioLoja.DiaSemana d : semana) {
            StoreOpeningHoursEntity e = atuais.remove((short) d.diaSemana());
            boolean novo = e == null;
            if (novo) {
                e = new StoreOpeningHoursEntity();
                e.setDiaSemana((short) d.diaSemana());
            }
            e.setAberto(d.aberto());
            e.setAbre(d.abre());
            e.setFecha(d.fecha());
            e.setUpdatedBy(username);
            e.setUpdatedAt(agora);
            if (novo) {
                em.persist(e);
            }
        }
        // Dia que saiu da semana enviada sai do cadastro.
        atuais.values().forEach(em::remove);
    }

    @Override
    @Transactional
    public HorarioLoja.DiaFechado salvarDiaFechado(HorarioLoja.DiaFechado dia) {
        StoreClosedDayEntity e = em.find(StoreClosedDayEntity.class, dia.dia());
        boolean novo = e == null;
        if (novo) {
            e = new StoreClosedDayEntity();
            e.setDia(dia.dia());
        }
        e.setMotivo(dia.motivo());
        e.setCreatedBy(dia.criadoPor());
        e.setCreatedAt(dia.criadoEm());
        if (novo) {
            em.persist(e);
        }
        return dia;
    }

    @Override
    @Transactional
    public boolean removerDiaFechado(LocalDate dia) {
        StoreClosedDayEntity e = em.find(StoreClosedDayEntity.class, dia);
        if (e == null) {
            return false;
        }
        em.remove(e);
        return true;
    }
}
