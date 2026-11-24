package com.sg.meuministerio.dto;

/**
 * Membro da igreja que ainda não faz parte do ministério.
 * Usado no select "Adicionar membro" do app MeuMinistério, sem expor
 * a listagem completa de membros (restrita a pastor/secretário).
 */
public record MembroDisponivelDTO(
        Long id,
        String nome,
        String documento,
        String telefone
) {}
