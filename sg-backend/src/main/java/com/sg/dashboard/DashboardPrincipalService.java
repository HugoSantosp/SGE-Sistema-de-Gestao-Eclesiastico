package com.sg.dashboard;

import com.sg.dashboard.dto.DashboardPrincipalDTO;
import com.sg.dashboard.dto.DashboardPrincipalDTO.Alerta;
import com.sg.dashboard.dto.DashboardPrincipalDTO.Atalho;
import com.sg.dashboard.dto.DashboardPrincipalDTO.Compromisso;
import com.sg.dashboard.dto.DashboardPrincipalDTO.FinanceiroResumo;
import com.sg.dashboard.dto.DashboardPrincipalDTO.Indicadores;
import com.sg.escala.Escala;
import com.sg.escala.EscalaData;
import com.sg.escala.EscalaRepository;
import com.sg.eventos.Evento;
import com.sg.eventos.EventoRepository;
import com.sg.financeiro.DashboardFinanceiroService;
import com.sg.financeiro.dto.DashboardResponseDTO;
import com.sg.membros.Membro;
import com.sg.membros.MembroRepository;
import com.sg.shared.enums.NivelAcesso;
import com.sg.shared.enums.StatusMembro;
import com.sg.shared.enums.StatusTarefa;
import com.sg.tarefas.Tarefa;
import com.sg.tarefas.TarefaRepository;
import com.sg.usuario.Usuario;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Monta a Visão Geral (dashboard principal) conforme o perfil do usuário.
 * <p>
 * Cada bloco respeita a mesma permissão do módulo de origem, para que a tela
 * nunca mostre dado que o endpoint específico negaria.
 */
@Service
public class DashboardPrincipalService {

    private static final int LIMITE_AGENDA = 5;

    private final MembroRepository membroRepository;
    private final TarefaRepository tarefaRepository;
    private final EventoRepository eventoRepository;
    private final EscalaRepository escalaRepository;
    private final DashboardFinanceiroService dashboardFinanceiroService;

    public DashboardPrincipalService(MembroRepository membroRepository,
                                     TarefaRepository tarefaRepository,
                                     EventoRepository eventoRepository,
                                     EscalaRepository escalaRepository,
                                     DashboardFinanceiroService dashboardFinanceiroService) {
        this.membroRepository = membroRepository;
        this.tarefaRepository = tarefaRepository;
        this.eventoRepository = eventoRepository;
        this.escalaRepository = escalaRepository;
        this.dashboardFinanceiroService = dashboardFinanceiroService;
    }

    @Transactional(readOnly = true)
    public DashboardPrincipalDTO montar(Usuario usuario, LocalDate inicio, LocalDate fim) {
        NivelAcesso nivel = usuario.getNivel();
        LocalDate hoje = LocalDate.now();

        boolean podeCadastros = podeVerCadastros(nivel);
        boolean podeFinanceiro = podeVerFinanceiro(nivel);

        List<Membro> membrosAtivos = podeCadastros
                ? membroRepository.findBySituacao(StatusMembro.ATIVO)
                : List.of();
        long membrosInativos = podeCadastros ? membroRepository.countBySituacao(StatusMembro.INATIVO) : 0;

        List<Tarefa> tarefasPendentes = podeCadastros
                ? tarefaRepository.findByStatusTarefa(StatusTarefa.PENDENTE)
                : List.of();
        long tarefasAtrasadas = tarefasPendentes.stream()
                .filter(t -> t.getDataTarefa() != null && t.getDataTarefa().isBefore(hoje))
                .count();

        List<Evento> eventos = eventoRepository.findProximos(hoje);
        List<Escala> escalas = escalaRepository.findAll();
        long escalasAbertas = escalas.stream().filter(Escala::isAberta).count();

        long aniversariantes = membrosAtivos.stream()
                .filter(m -> m.getDataNasc() != null && m.getDataNasc().getMonthValue() == hoje.getMonthValue())
                .count();

        Indicadores indicadores = new Indicadores(
                podeCadastros ? (long) membrosAtivos.size() : null,
                podeCadastros ? membrosInativos : null,
                podeCadastros ? (long) tarefasPendentes.size() : null,
                podeCadastros ? tarefasAtrasadas : null,
                (long) eventos.size(),
                escalasAbertas,
                podeCadastros ? aniversariantes : null);

        FinanceiroResumo financeiro = podeFinanceiro
                ? resumoFinanceiro(inicio, fim)
                : null;

        return new DashboardPrincipalDTO(
                nivel.name(),
                inicio,
                fim,
                indicadores,
                financeiro,
                alertas(indicadores, financeiro),
                agenda(eventos, escalas, hoje),
                atalhos(nivel));
    }

    private FinanceiroResumo resumoFinanceiro(LocalDate inicio, LocalDate fim) {
        DashboardResponseDTO d = dashboardFinanceiroService.calcular(inicio, fim);
        DashboardResponseDTO.Indicadores i = d.indicadores();
        return new FinanceiroResumo(
                i.receitasRecebidas(),
                i.despesasPagas(),
                i.resultado(),
                i.saldoDisponivel(),
                i.contasPendentes(),
                d.contasVencidas() == null ? 0 : d.contasVencidas().size());
    }

    private List<Alerta> alertas(Indicadores indicadores, FinanceiroResumo financeiro) {
        List<Alerta> lista = new ArrayList<>();

        if (financeiro != null && financeiro.contasVencidas() > 0) {
            lista.add(new Alerta("FINANCEIRO", "Contas vencidas",
                    financeiro.contasVencidas() + " conta(s) a pagar em atraso",
                    "CRITICO", "/financeiro/pagar"));
        }
        if (financeiro != null && financeiro.contasPendentes() != null
                && financeiro.contasPendentes().compareTo(BigDecimal.ZERO) > 0) {
            lista.add(new Alerta("FINANCEIRO", "Contas em aberto",
                    "Há contas a pagar pendentes no período",
                    "ATENCAO", "/financeiro/pagar"));
        }
        if (indicadores.tarefasAtrasadas() != null && indicadores.tarefasAtrasadas() > 0) {
            lista.add(new Alerta("TAREFAS", "Tarefas atrasadas",
                    indicadores.tarefasAtrasadas() + " tarefa(s) com data vencida",
                    "ATENCAO", "/tarefas"));
        }
        if (indicadores.aniversariantesMes() != null && indicadores.aniversariantesMes() > 0) {
            lista.add(new Alerta("MEMBROS", "Aniversariantes do mês",
                    indicadores.aniversariantesMes() + " membro(s) fazem aniversário",
                    "INFO", "/membros"));
        }

        return lista;
    }

    private List<Compromisso> agenda(List<Evento> eventos, List<Escala> escalas, LocalDate hoje) {
        List<Compromisso> lista = new ArrayList<>();

        eventos.stream()
                .filter(e -> e.getData() != null)
                .forEach(e -> lista.add(new Compromisso(
                        e.getData(), e.getHora(), e.getTitulo(), "EVENTO", e.getLocal())));

        escalas.stream()
                .flatMap(e -> e.getDatas().stream())
                .filter(d -> d.getData() != null && !d.getData().isBefore(hoje))
                .forEach(d -> lista.add(new Compromisso(
                        d.getData(), d.getHorario(), d.getNomeEvento(), "ESCALA", d.getLocal())));

        return lista.stream()
                .sorted(Comparator.comparing(Compromisso::data)
                        .thenComparing(c -> c.hora() == null ? java.time.LocalTime.MAX : c.hora()))
                .limit(LIMITE_AGENDA)
                .toList();
    }

    private List<Atalho> atalhos(NivelAcesso nivel) {
        return switch (nivel) {
            case PASTOR_PRESIDENTE -> List.of(
                    new Atalho("Membros", "bi-people", "/membros"),
                    new Atalho("Financeiro", "bi-cash-stack", "/financeiro/dashboard"),
                    new Atalho("Escalas", "bi-calendar-week", "/escalas"),
                    new Atalho("Tarefas", "bi-check2-square", "/tarefas"));
            case PASTOR_AUXILIAR -> List.of(
                    new Atalho("Membros", "bi-people", "/membros"),
                    new Atalho("Escalas", "bi-calendar-week", "/escalas"),
                    new Atalho("Tarefas", "bi-check2-square", "/tarefas"));
            case TESOUREIRO -> List.of(
                    new Atalho("Contas a Pagar", "bi-arrow-down-circle", "/financeiro/pagar"),
                    new Atalho("Contas a Receber", "bi-arrow-up-circle", "/financeiro/receber"),
                    new Atalho("Relatórios", "bi-file-earmark-bar-graph", "/financeiro/relatorios"));
            case SECRETARIO -> List.of(
                    new Atalho("Membros", "bi-people", "/membros"),
                    new Atalho("Tarefas", "bi-check2-square", "/tarefas"),
                    new Atalho("Eventos", "bi-calendar-event", "/eventos"));
            case MEMBRO -> List.of(
                    new Atalho("Escalas", "bi-calendar-week", "/escalas"));
        };
    }

    /** Mesma permissão de /api/membros e /api/tarefas. */
    private boolean podeVerCadastros(NivelAcesso nivel) {
        return nivel == NivelAcesso.PASTOR_PRESIDENTE
                || nivel == NivelAcesso.PASTOR_AUXILIAR
                || nivel == NivelAcesso.SECRETARIO;
    }

    /** Mesma permissão de /api/financeiro/dashboard. */
    private boolean podeVerFinanceiro(NivelAcesso nivel) {
        return nivel == NivelAcesso.PASTOR_PRESIDENTE
                || nivel == NivelAcesso.PASTOR_AUXILIAR
                || nivel == NivelAcesso.TESOUREIRO;
    }
}
