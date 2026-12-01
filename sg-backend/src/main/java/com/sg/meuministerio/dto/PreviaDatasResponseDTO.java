package com.sg.meuministerio.dto;

import com.sg.shared.enums.DiaSemana;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * Resultado da prévia/geração de datas de escala.
 * <p>
 * Na prévia nada é gravado: cada item indica se a data já existe na escala.
 * Na geração, apenas os itens com {@code jaExiste = false} são persistidos.
 */
public record PreviaDatasResponseDTO(
        List<DataGeradaDTO> datas,
        int total,
        int totalNovas,
        int totalExistentes
) {

    public record DataGeradaDTO(
            Long cultoFixoId,
            String nomeEvento,
            LocalDate data,
            DiaSemana diaSemana,
            LocalTime horario,
            String local,
            boolean jaExiste
    ) {}
}
