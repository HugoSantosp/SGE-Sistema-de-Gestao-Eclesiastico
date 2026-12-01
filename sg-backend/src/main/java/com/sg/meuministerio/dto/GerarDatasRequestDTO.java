package com.sg.meuministerio.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.util.List;

/**
 * Pedido de geração automática de datas de escala a partir dos cultos fixos
 * cadastrados na igreja.
 */
public record GerarDatasRequestDTO(
        @NotEmpty List<Long> cultoFixoIds,
        @NotNull LocalDate inicio,
        @NotNull LocalDate fim
) {}
