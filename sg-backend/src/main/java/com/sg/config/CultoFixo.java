package com.sg.config;

import com.sg.shared.enums.DiaSemana;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Culto recorrente da igreja (ex.: quarta 19:30 Culto de Ensino,
 * domingo 18:00 Culto de Celebração).
 * <p>
 * Serve de modelo para o líder de ministério gerar as datas de uma escala
 * no app MeuMinistério, evitando recriar as mesmas datas todo mês.
 * <p>
 * O SGE é single-tenant, então a configuração é única e não guarda igreja.
 */
@Entity
@Table(name = "cultos_fixos")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class CultoFixo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @EqualsAndHashCode.Include
    private Long id;

    @Column(nullable = false, length = 120)
    private String nome;

    @Enumerated(EnumType.STRING)
    @Column(name = "dia_semana", nullable = false, length = 10)
    private DiaSemana diaSemana;

    @Column(nullable = false)
    private LocalTime horario;

    @Column(nullable = false, length = 120)
    private String local;

    @Column(nullable = false)
    private Boolean ativo = true;

    @Column(name = "data_cad", nullable = false)
    private LocalDate dataCad;
}
