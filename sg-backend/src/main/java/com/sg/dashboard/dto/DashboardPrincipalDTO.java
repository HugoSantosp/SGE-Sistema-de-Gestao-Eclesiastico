package com.sg.dashboard.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * Visão Geral — dashboard principal, enxuto e montado conforme o perfil.
 * <p>
 * Bloco que o perfil não pode ver chega nulo (ou com campos nulos) e o
 * Angular simplesmente não o renderiza. Todos os números são calculados aqui.
 */
public record DashboardPrincipalDTO(
        String perfil,
        LocalDate inicio,
        LocalDate fim,
        Indicadores indicadores,
        FinanceiroResumo financeiro,
        List<Alerta> alertas,
        List<Compromisso> agenda,
        List<Atalho> atalhos
) {

    /** Campos nulos indicam bloco sem permissão para o perfil. */
    public record Indicadores(
            Long membrosAtivos,
            Long membrosInativos,
            Long tarefasPendentes,
            Long tarefasAtrasadas,
            Long eventosProximos,
            Long escalasAbertas,
            Long aniversariantesMes
    ) {}

    /** Nulo quando o perfil não tem acesso ao financeiro. */
    public record FinanceiroResumo(
            BigDecimal receitasRecebidas,
            BigDecimal despesasPagas,
            BigDecimal resultado,
            BigDecimal saldoDisponivel,
            BigDecimal contasPendentes,
            long contasVencidas
    ) {}

    /** severidade: INFO, ATENCAO ou CRITICO. */
    public record Alerta(String tipo, String titulo, String detalhe, String severidade, String rota) {}

    /** tipo: EVENTO ou ESCALA. */
    public record Compromisso(LocalDate data, LocalTime hora, String titulo, String tipo, String local) {}

    public record Atalho(String label, String icone, String rota) {}
}
