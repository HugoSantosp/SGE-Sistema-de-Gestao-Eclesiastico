package com.sg.meuministerio.dto;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Data em que o usuário logado é o ministro designado, com o resumo do repertório.
 * Usado pela tela de repertórios do MeuMinistério.
 */
public record RepertorioResumoDTO(
        Long dataId,
        Long escalaId,
        String escalaTitulo,
        String ministerioNome,
        String nomeEvento,
        LocalDate data,
        LocalTime horario,
        String local,
        boolean escalaAberta,
        long musicasCount
) {}
