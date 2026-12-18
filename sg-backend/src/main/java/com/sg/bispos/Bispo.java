package com.sg.bispos;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDate;

@Entity
@Table(name = "bispos")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class Bispo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @EqualsAndHashCode.Include
    private Long id;

    @Column(nullable = false, length = 50)
    private String nome;

    @Column(nullable = false, length = 50)
    private String email;

    @Column(length = 20)
    private String documento;

    @Column(length = 20)
    private String telefone;

    @Column(length = 150)
    private String endereco;

    @Column(length = 150)
    @Convert(converter = com.sg.shared.util.FotoPathConverter.class)
    private String foto;

    @Column(name = "data_cad")
    private LocalDate dataCad;

    @Column(name = "data_nasc")
    private LocalDate dataNasc;

    /**
     * Marca registros internos do sistema (ex.: Super ADM), que não representam
     * um pastor real e por isso não aparecem na listagem de Pastores Sênior.
     */
    @Column(nullable = false, columnDefinition = "BOOLEAN DEFAULT FALSE")
    @Builder.Default
    private boolean sistema = false;
}
