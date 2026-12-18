package com.sg.meuministerio;

import com.sg.escala.Escala;
import com.sg.escala.EscalaConfirmacaoRepository;
import com.sg.escala.EscalaConflitoService;
import com.sg.escala.EscalaData;
import com.sg.escala.EscalaDataRepository;
import com.sg.escala.EscalaRepository;
import com.sg.escala.EscalaService;
import com.sg.config.CultoFixo;
import com.sg.config.CultoFixoRepository;
import com.sg.membros.MembroRepository;
import com.sg.meuministerio.dto.GerarDatasRequestDTO;
import com.sg.meuministerio.dto.PreviaDatasResponseDTO;
import com.sg.ministerios.MinisterioMembroRepository;
import com.sg.ministerios.MinisterioRepository;
import com.sg.shared.enums.DiaSemana;
import com.sg.shared.enums.NivelAcesso;
import com.sg.shared.exceptions.BusinessException;
import com.sg.usuario.Usuario;
import com.sg.usuario.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Geração automática de datas de escala a partir dos cultos fixos da igreja.
 * Janeiro/2027: quartas 6, 13, 20, 27 e domingos 3, 10, 17, 24, 31.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("MeuMinistério - geração de datas pelos cultos fixos")
class GeracaoDatasEscalaTest {

    @Mock private MinisterioRepository ministerioRepository;
    @Mock private MinisterioMembroRepository ministerioMembroRepository;
    @Mock private MembroRepository membroRepository;
    @Mock private EscalaRepository escalaRepository;
    @Mock private EscalaDataRepository escalaDataRepository;
    @Mock private EscalaConfirmacaoRepository confirmacaoRepository;
    @Mock private EscalaService escalaService;
    @Mock private EscalaConflitoService escalaConflitoService;
    @Mock private UsuarioRepository usuarioRepository;
    @Mock private com.sg.usuario.UsuarioService usuarioService;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private CultoFixoRepository cultoFixoRepository;
    @Mock private com.sg.escala.EscalaDesignacaoRepository designacaoRepository;

    private MeuMinisterioService service;

    private static final Long ESCALA_ID = 5L;
    private static final LocalDate INICIO = LocalDate.of(2027, 1, 1);
    private static final LocalDate FIM = LocalDate.of(2027, 1, 31);

    @BeforeEach
    void setUp() {
        service = new MeuMinisterioService(
                ministerioRepository, ministerioMembroRepository, membroRepository,
                escalaRepository, escalaDataRepository, confirmacaoRepository,
                escalaService, escalaConflitoService, usuarioRepository, usuarioService, passwordEncoder,
                cultoFixoRepository, designacaoRepository);
    }

    private Usuario pastor() {
        return Usuario.builder().id(1L).nome("Pastor").nivel(NivelAcesso.PASTOR_PRESIDENTE).build();
    }

    private void escalaAberta() {
        when(escalaRepository.findById(ESCALA_ID)).thenReturn(Optional.of(
                Escala.builder().id(ESCALA_ID).titulo("Cultos").ministerioId(7L).aberta(true).build()));
    }

    private CultoFixo quarta() {
        return CultoFixo.builder().id(1L).nome("Culto de Ensino")
                .diaSemana(DiaSemana.QUARTA).horario(LocalTime.of(19, 30))
                .local("Templo").ativo(true).build();
    }

    private CultoFixo domingo() {
        return CultoFixo.builder().id(2L).nome("Culto de Celebração")
                .diaSemana(DiaSemana.DOMINGO).horario(LocalTime.of(18, 0))
                .local("Templo").ativo(true).build();
    }

    private GerarDatasRequestDTO pedido(LocalDate inicio, LocalDate fim) {
        return new GerarDatasRequestDTO(List.of(1L, 2L), inicio, fim);
    }

    @Test
    @DisplayName("Prévia calcula as datas de quarta e domingo sem gravar nada")
    void previaNaoGrava() {
        escalaAberta();
        when(cultoFixoRepository.findAllById(List.of(1L, 2L))).thenReturn(List.of(quarta(), domingo()));
        when(escalaDataRepository.findByEscalaIdOrderByDataAscHorarioAsc(ESCALA_ID)).thenReturn(List.of());

        PreviaDatasResponseDTO resultado = service.previaDatas(ESCALA_ID, pedido(INICIO, FIM), pastor());

        assertEquals(9, resultado.total());
        assertEquals(9, resultado.totalNovas());
        assertEquals(0, resultado.totalExistentes());
        assertEquals(LocalDate.of(2027, 1, 3), resultado.datas().get(0).data());
        assertEquals(LocalDate.of(2027, 1, 31), resultado.datas().get(8).data());
        verify(escalaDataRepository, never()).save(any());
    }

    @Test
    @DisplayName("Geração persiste apenas as datas que ainda não existem")
    void geracaoIgnoraExistentes() {
        escalaAberta();
        when(cultoFixoRepository.findAllById(List.of(1L, 2L))).thenReturn(List.of(quarta(), domingo()));
        when(escalaDataRepository.findByEscalaIdOrderByDataAscHorarioAsc(ESCALA_ID)).thenReturn(List.of(
                EscalaData.builder().escala(Escala.builder().id(ESCALA_ID).build())
                        .nomeEvento("Culto de Ensino").data(LocalDate.of(2027, 1, 6))
                        .horario(LocalTime.of(19, 30)).local("Templo").build()));

        PreviaDatasResponseDTO resultado = service.gerarDatas(ESCALA_ID, pedido(INICIO, FIM), pastor());

        assertEquals(9, resultado.total());
        assertEquals(8, resultado.totalNovas());
        assertEquals(1, resultado.totalExistentes());
        verify(escalaDataRepository, times(8)).save(any());
    }

    @Test
    @DisplayName("Escala fechada não recebe datas")
    void escalaFechada() {
        when(escalaRepository.findById(ESCALA_ID)).thenReturn(Optional.of(
                Escala.builder().id(ESCALA_ID).titulo("Cultos").ministerioId(7L).aberta(false).build()));

        BusinessException erro = assertThrows(BusinessException.class,
                () -> service.gerarDatas(ESCALA_ID, pedido(INICIO, FIM), pastor()));

        assertTrue(erro.getMessage().contains("fechada"));
        verify(escalaDataRepository, never()).save(any());
    }

    @Test
    @DisplayName("Intervalo maior que 12 meses é recusado")
    void intervaloMuitoLongo() {
        escalaAberta();

        BusinessException erro = assertThrows(BusinessException.class,
                () -> service.previaDatas(ESCALA_ID, pedido(INICIO, INICIO.plusMonths(13)), pastor()));

        assertTrue(erro.getMessage().contains("12 meses"));
    }

    @Test
    @DisplayName("Data inicial posterior à final é recusada")
    void intervaloInvertido() {
        escalaAberta();

        BusinessException erro = assertThrows(BusinessException.class,
                () -> service.previaDatas(ESCALA_ID, pedido(FIM, INICIO), pastor()));

        assertTrue(erro.getMessage().contains("inicial"));
    }

    @Test
    @DisplayName("Culto desativado não pode ser usado na geração")
    void cultoDesativado() {
        escalaAberta();
        CultoFixo inativo = quarta();
        inativo.setAtivo(false);
        when(cultoFixoRepository.findAllById(List.of(1L, 2L))).thenReturn(List.of(inativo));

        BusinessException erro = assertThrows(BusinessException.class,
                () -> service.previaDatas(ESCALA_ID, pedido(INICIO, FIM), pastor()));

        assertTrue(erro.getMessage().contains("desativado"));
    }
}
