package com.sg.config;

import com.sg.shared.enums.DiaSemana;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalTime;
import java.util.List;

@Repository
public interface CultoFixoRepository extends JpaRepository<CultoFixo, Long> {

    List<CultoFixo> findAllByOrderByDiaSemanaAscHorarioAsc();

    List<CultoFixo> findByAtivoTrueOrderByDiaSemanaAscHorarioAsc();

    boolean existsByDiaSemanaAndHorario(DiaSemana diaSemana, LocalTime horario);

    boolean existsByDiaSemanaAndHorarioAndIdNot(DiaSemana diaSemana, LocalTime horario, Long id);
}
