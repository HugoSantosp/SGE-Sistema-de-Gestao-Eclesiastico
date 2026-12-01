package com.sg.config.dto;

import com.sg.config.CultoFixo;
import com.sg.shared.enums.DiaSemana;

import java.time.LocalTime;

public record CultoFixoResponseDTO(
        Long id,
        String nome,
        DiaSemana diaSemana,
        LocalTime horario,
        String local,
        Boolean ativo
) {
    public static CultoFixoResponseDTO fromEntity(CultoFixo c) {
        return new CultoFixoResponseDTO(
                c.getId(), c.getNome(), c.getDiaSemana(),
                c.getHorario(), c.getLocal(), c.getAtivo());
    }
}
