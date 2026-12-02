package com.sg.meuministerio.dto;

import com.sg.escala.dto.EscalaMusicaDTO;

import java.util.List;

/** Detalhe do repertório de uma data em que o usuário é o ministro designado. */
public record RepertorioDetalheDTO(
        RepertorioResumoDTO resumo,
        List<EscalaMusicaDTO> musicas
) {}
