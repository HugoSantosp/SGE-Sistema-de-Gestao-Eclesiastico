package com.sg.config.dto;

import com.sg.shared.enums.DiaSemana;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalTime;

public record CultoFixoRequestDTO(
        @NotBlank @Size(max = 120) String nome,
        @NotNull DiaSemana diaSemana,
        @NotNull LocalTime horario,
        @NotBlank @Size(max = 120) String local,
        Boolean ativo
) {}
