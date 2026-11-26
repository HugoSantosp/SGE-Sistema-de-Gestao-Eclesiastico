package com.sg.dashboard;

import com.sg.dashboard.dto.DashboardPrincipalDTO;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

/**
 * Visão Geral: cada bloco respeita a permissão do módulo de origem.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("Dashboard principal - blocos por perfil")
class DashboardPrincipalServiceTest {

    @Mock private MembroRepository membroRepository;
    @Mock private TarefaRepository tarefaRepository;
    @Mock private EventoRepository eventoRepository;
    @Mock private EscalaRepository escalaRepository;
    @Mock private DashboardFinanceiroService dashboardFinanceiroService;

    private DashboardPrincipalService service;

    private final LocalDate hoje = LocalDate.now();
    private final LocalDate inicio = hoje.withDayOfMonth(1);
    private final LocalDate fim = hoje.withDayOfMonth(hoje.lengthOfMonth());

    @BeforeEach
    void setUp() {
        service = new DashboardPrincipalService(membroRepository, tarefaRepository,
                eventoRepository, escalaRepository, dashboardFinanceiroService);

        lenient().when(eventoRepository.findProximos(any())).thenReturn(List.of());
        lenient().when(escalaRepository.findAll()).thenReturn(List.of());
    }

    private Usuario usuario(NivelAcesso nivel) {
        return Usuario.builder().id(1L).nome("Teste").nivel(nivel).build();
    }

    private DashboardResponseDTO financeiro(long contasVencidas) {
        List<DashboardResponseDTO.ContaResumo> vencidas = new java.util.ArrayList<>();
        for (int i = 0; i < contasVencidas; i++) {
            vencidas.add(new DashboardResponseDTO.ContaResumo(
                    (long) i, "Conta " + i, hoje.minusDays(3),
                    new BigDecimal("100.00"), BigDecimal.ZERO, new BigDecimal("100.00"), "VENCIDA"));
        }
        return new DashboardResponseDTO(inicio, fim,
                new DashboardResponseDTO.Indicadores(
                        new BigDecimal("1000.00"), new BigDecimal("400.00"), new BigDecimal("600.00"),
                        new BigDecimal("250.00"), new BigDecimal("5000.00"), new BigDecimal("5600.00")),
                null, List.of(), List.of(), List.of(), List.of(), List.of(), vencidas);
    }

    @Test
    @DisplayName("Tesoureiro vê financeiro e não vê membros nem tarefas")
    void tesoureiroVeFinanceiroSemCadastros() {
        when(dashboardFinanceiroService.calcular(inicio, fim)).thenReturn(financeiro(2));

        DashboardPrincipalDTO dto = service.montar(usuario(NivelAcesso.TESOUREIRO), inicio, fim);

        assertNotNull(dto.financeiro());
        assertEquals(new BigDecimal("600.00"), dto.financeiro().resultado());
        assertEquals(2, dto.financeiro().contasVencidas());
        assertNull(dto.indicadores().membrosAtivos());
        assertNull(dto.indicadores().tarefasPendentes());
        assertEquals("TESOUREIRO", dto.perfil());
    }

    @Test
    @DisplayName("Secretário vê cadastros e não vê financeiro")
    void secretarioVeCadastrosSemFinanceiro() {
        when(membroRepository.findBySituacao(StatusMembro.ATIVO))
                .thenReturn(List.of(Membro.builder().id(1L).nome("Ana").build()));
        when(membroRepository.countBySituacao(StatusMembro.INATIVO)).thenReturn(3L);
        when(tarefaRepository.findByStatusTarefa(StatusTarefa.PENDENTE)).thenReturn(List.of());

        DashboardPrincipalDTO dto = service.montar(usuario(NivelAcesso.SECRETARIO), inicio, fim);

        assertNull(dto.financeiro());
        assertEquals(1L, dto.indicadores().membrosAtivos());
        assertEquals(3L, dto.indicadores().membrosInativos());
        assertEquals(0L, dto.indicadores().tarefasPendentes());
    }

    @Test
    @DisplayName("Presidente vê os dois blocos")
    void presidenteVeTudo() {
        when(membroRepository.findBySituacao(StatusMembro.ATIVO)).thenReturn(List.of());
        when(membroRepository.countBySituacao(StatusMembro.INATIVO)).thenReturn(0L);
        when(tarefaRepository.findByStatusTarefa(StatusTarefa.PENDENTE)).thenReturn(List.of());
        when(dashboardFinanceiroService.calcular(inicio, fim)).thenReturn(financeiro(0));

        DashboardPrincipalDTO dto = service.montar(usuario(NivelAcesso.PASTOR_PRESIDENTE), inicio, fim);

        assertNotNull(dto.financeiro());
        assertNotNull(dto.indicadores().membrosAtivos());
    }

    @Test
    @DisplayName("Tarefas com data vencida contam como atrasadas e geram alerta")
    void tarefasAtrasadasGeramAlerta() {
        when(membroRepository.findBySituacao(StatusMembro.ATIVO)).thenReturn(List.of());
        when(membroRepository.countBySituacao(StatusMembro.INATIVO)).thenReturn(0L);
        when(tarefaRepository.findByStatusTarefa(StatusTarefa.PENDENTE)).thenReturn(List.of(
                Tarefa.builder().id(1L).titulo("Atrasada").dataTarefa(hoje.minusDays(2))
                        .statusTarefa(StatusTarefa.PENDENTE).build(),
                Tarefa.builder().id(2L).titulo("Futura").dataTarefa(hoje.plusDays(2))
                        .statusTarefa(StatusTarefa.PENDENTE).build()));

        DashboardPrincipalDTO dto = service.montar(usuario(NivelAcesso.SECRETARIO), inicio, fim);

        assertEquals(2L, dto.indicadores().tarefasPendentes());
        assertEquals(1L, dto.indicadores().tarefasAtrasadas());
        assertTrue(dto.alertas().stream().anyMatch(a -> a.titulo().equals("Tarefas atrasadas")));
    }

    @Test
    @DisplayName("Aniversariantes do mês contam apenas membros ativos")
    void aniversariantesDoMes() {
        when(membroRepository.findBySituacao(StatusMembro.ATIVO)).thenReturn(List.of(
                Membro.builder().id(1L).nome("Ana").dataNasc(hoje.withMonth(hoje.getMonthValue())).build(),
                Membro.builder().id(2L).nome("Bia").dataNasc(hoje.plusMonths(2)).build()));
        when(membroRepository.countBySituacao(StatusMembro.INATIVO)).thenReturn(0L);
        when(tarefaRepository.findByStatusTarefa(StatusTarefa.PENDENTE)).thenReturn(List.of());

        DashboardPrincipalDTO dto = service.montar(usuario(NivelAcesso.SECRETARIO), inicio, fim);

        assertEquals(1L, dto.indicadores().aniversariantesMes());
    }

    @Test
    @DisplayName("Agenda mistura eventos e escalas em ordem de data")
    void agendaOrdenada() {
        when(membroRepository.findBySituacao(StatusMembro.ATIVO)).thenReturn(List.of());
        when(membroRepository.countBySituacao(StatusMembro.INATIVO)).thenReturn(0L);
        when(tarefaRepository.findByStatusTarefa(StatusTarefa.PENDENTE)).thenReturn(List.of());

        Evento evento = Evento.builder().id(1L).titulo("Culto").data(hoje.plusDays(5))
                .hora(LocalTime.of(19, 0)).local("Templo").build();
        when(eventoRepository.findProximos(any())).thenReturn(List.of(evento));

        Escala escala = Escala.builder().id(1L).titulo("Louvor").aberta(true).build();
        EscalaData data = EscalaData.builder().id(1L).escala(escala).nomeEvento("Ensaio")
                .data(hoje.plusDays(2)).horario(LocalTime.of(20, 0)).build();
        escala.setDatas(List.of(data));
        when(escalaRepository.findAll()).thenReturn(List.of(escala));

        DashboardPrincipalDTO dto = service.montar(usuario(NivelAcesso.SECRETARIO), inicio, fim);

        assertEquals(2, dto.agenda().size());
        assertEquals("Ensaio", dto.agenda().get(0).titulo());
        assertEquals("ESCALA", dto.agenda().get(0).tipo());
        assertEquals("Culto", dto.agenda().get(1).titulo());
        assertEquals(1L, dto.indicadores().escalasAbertas());
    }

    @Test
    @DisplayName("Atalhos mudam conforme o perfil")
    void atalhosPorPerfil() {
        when(membroRepository.findBySituacao(StatusMembro.ATIVO)).thenReturn(List.of());
        when(membroRepository.countBySituacao(StatusMembro.INATIVO)).thenReturn(0L);
        when(tarefaRepository.findByStatusTarefa(StatusTarefa.PENDENTE)).thenReturn(List.of());

        DashboardPrincipalDTO secretario = service.montar(usuario(NivelAcesso.SECRETARIO), inicio, fim);
        assertTrue(secretario.atalhos().stream().anyMatch(a -> a.rota().equals("/membros")));

        when(dashboardFinanceiroService.calcular(inicio, fim)).thenReturn(financeiro(0));
        DashboardPrincipalDTO tesoureiro = service.montar(usuario(NivelAcesso.TESOUREIRO), inicio, fim);
        assertTrue(tesoureiro.atalhos().stream().anyMatch(a -> a.rota().equals("/financeiro/pagar")));
        assertTrue(tesoureiro.atalhos().stream().noneMatch(a -> a.rota().equals("/membros")));
    }
}
