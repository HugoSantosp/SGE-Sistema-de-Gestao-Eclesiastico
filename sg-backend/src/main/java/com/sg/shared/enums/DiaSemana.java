package com.sg.shared.enums;

import java.time.DayOfWeek;

/**
 * Dia da semana de um culto fixo da igreja.
 * <p>
 * Usado na configuração de cultos recorrentes (ex.: quarta e domingo) para
 * gerar automaticamente as datas de uma escala no app MeuMinistério.
 */
public enum DiaSemana {
    SEGUNDA(DayOfWeek.MONDAY),
    TERCA(DayOfWeek.TUESDAY),
    QUARTA(DayOfWeek.WEDNESDAY),
    QUINTA(DayOfWeek.THURSDAY),
    SEXTA(DayOfWeek.FRIDAY),
    SABADO(DayOfWeek.SATURDAY),
    DOMINGO(DayOfWeek.SUNDAY);

    private final DayOfWeek dayOfWeek;

    DiaSemana(DayOfWeek dayOfWeek) {
        this.dayOfWeek = dayOfWeek;
    }

    public DayOfWeek toDayOfWeek() {
        return dayOfWeek;
    }

    public static DiaSemana fromDayOfWeek(DayOfWeek dayOfWeek) {
        for (DiaSemana dia : values()) {
            if (dia.dayOfWeek == dayOfWeek) return dia;
        }
        throw new IllegalArgumentException("Dia da semana sem correspondência: " + dayOfWeek);
    }
}
