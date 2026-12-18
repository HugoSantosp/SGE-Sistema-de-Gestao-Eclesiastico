package com.sg.meuministerio;

import com.sg.escala.EscalaConfirmacaoRepository;
import com.sg.escala.EscalaConflitoService;
import com.sg.escala.EscalaDataRepository;
import com.sg.escala.EscalaRepository;
import com.sg.escala.EscalaService;
import com.sg.membros.Membro;
import com.sg.membros.MembroRepository;
import com.sg.meuministerio.dto.MembroDisponivelDTO;
import com.sg.ministerios.MinisterioMembro;
import com.sg.ministerios.MinisterioMembroRepository;
import com.sg.ministerios.MinisterioRepository;
import com.sg.shared.enums.NivelAcesso;
import com.sg.shared.enums.PapelMinisterio;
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

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Membros disponíveis para o select "Adicionar membro" do app MeuMinistério.
 * O líder não tem acesso a GET /api/membros, então o próprio app expõe
 * apenas os membros da igreja que ainda não estão no ministério.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("MeuMinistério - membros disponíveis para o líder")
class MeuMinisterioServiceTest {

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
    @Mock private com.sg.config.CultoFixoRepository cultoFixoRepository;
    @Mock private com.sg.escala.EscalaDesignacaoRepository designacaoRepository;

    private MeuMinisterioService service;

    private static final Long MINISTERIO_ID = 7L;

    @BeforeEach
    void setUp() {
        service = new MeuMinisterioService(
                ministerioRepository, ministerioMembroRepository, membroRepository,
                escalaRepository, escalaDataRepository, confirmacaoRepository,
                escalaService, escalaConflitoService, usuarioRepository, usuarioService, passwordEncoder, cultoFixoRepository,
                designacaoRepository);
    }

    private Membro membro(Long id, String nome) {
        return Membro.builder().id(id).nome(nome).build();
    }

    private Usuario lider(Long membroId) {
        return Usuario.builder().id(1L).nivel(NivelAcesso.MEMBRO).idPessoa(membroId).build();
    }

    private void liderDoMinisterio(Long membroId) {
        when(membroRepository.findById(membroId)).thenReturn(Optional.of(membro(membroId, "Líder")));
        when(ministerioMembroRepository.existsByMinisterioIdAndMembroIdAndPapel(
                MINISTERIO_ID, membroId, PapelMinisterio.LIDER)).thenReturn(true);
    }

    @Test
    @DisplayName("Líder recebe apenas os membros que ainda não estão no ministério")
    void liderRecebeApenasMembrosDisponiveis() {
        liderDoMinisterio(10L);
        when(ministerioRepository.existsById(MINISTERIO_ID)).thenReturn(true);

        Membro jaEsta = membro(20L, "Já está");
        Membro disponivel = membro(21L, "Disponível");

        when(ministerioMembroRepository.findByMinisterioId(MINISTERIO_ID))
                .thenReturn(List.of(MinisterioMembro.builder().membro(jaEsta).papel(PapelMinisterio.INTEGRANTE).build()));
        when(membroRepository.findAll()).thenReturn(List.of(jaEsta, disponivel));

        List<MembroDisponivelDTO> resultado = service.listarMembrosDisponiveis(MINISTERIO_ID, lider(10L));

        assertEquals(1, resultado.size());
        assertEquals(21L, resultado.get(0).id());
        assertEquals("Disponível", resultado.get(0).nome());
    }

    @Test
    @DisplayName("Lista vem ordenada por nome, ignorando maiúsculas")
    void listaOrdenadaPorNome() {
        liderDoMinisterio(10L);
        when(ministerioRepository.existsById(MINISTERIO_ID)).thenReturn(true);
        when(ministerioMembroRepository.findByMinisterioId(MINISTERIO_ID)).thenReturn(List.of());
        when(membroRepository.findAll()).thenReturn(List.of(
                membro(1L, "carlos"), membro(2L, "Ana"), membro(3L, "Bruno")));

        List<MembroDisponivelDTO> resultado = service.listarMembrosDisponiveis(MINISTERIO_ID, lider(10L));

        assertEquals(List.of("Ana", "Bruno", "carlos"), resultado.stream().map(MembroDisponivelDTO::nome).toList());
    }

    @Test
    @DisplayName("Pastor tem acesso ampliado e também consulta a lista")
    void pastorConsultaLista() {
        when(ministerioRepository.existsById(MINISTERIO_ID)).thenReturn(true);
        when(ministerioMembroRepository.findByMinisterioId(MINISTERIO_ID)).thenReturn(List.of());
        when(membroRepository.findAll()).thenReturn(List.of(membro(1L, "Ana")));

        Usuario pastor = Usuario.builder().id(2L).nivel(NivelAcesso.PASTOR_PRESIDENTE).build();
        List<MembroDisponivelDTO> resultado = service.listarMembrosDisponiveis(MINISTERIO_ID, pastor);

        assertEquals(1, resultado.size());
    }

    @Test
    @DisplayName("Usuário que não é líder do ministério recebe acesso negado")
    void naoLiderRecebeAcessoNegado() {
        when(membroRepository.findById(30L)).thenReturn(Optional.of(membro(30L, "Integrante")));
        when(ministerioMembroRepository.existsByMinisterioIdAndMembroIdAndPapel(
                MINISTERIO_ID, 30L, PapelMinisterio.LIDER)).thenReturn(false);

        BusinessException erro = assertThrows(BusinessException.class,
                () -> service.listarMembrosDisponiveis(MINISTERIO_ID, lider(30L)));

        assertTrue(erro.getMessage().contains("Acesso negado"));
    }

    @Test
    @DisplayName("Ministério inexistente retorna 404")
    void ministerioInexistente() {
        liderDoMinisterio(10L);
        when(ministerioRepository.existsById(MINISTERIO_ID)).thenReturn(false);

        assertThrows(com.sg.shared.exceptions.ResourceNotFoundException.class,
                () -> service.listarMembrosDisponiveis(MINISTERIO_ID, lider(10L)));
    }

    // ===== REPERTÓRIO DO MINISTRO DESIGNADO =====

    private com.sg.escala.EscalaData dataDeEscala(Long dataId, Long escalaId, Long ministerioId) {
        var escala = com.sg.escala.Escala.builder()
                .id(escalaId).titulo("Culto").ministerioId(ministerioId).aberta(true).build();
        return com.sg.escala.EscalaData.builder()
                .id(dataId).escala(escala).nomeEvento("Culto de Celebração")
                .data(java.time.LocalDate.of(2026, 12, 6))
                .horario(java.time.LocalTime.of(18, 0)).local("Templo").build();
    }

    private com.sg.escala.EscalaDesignacao designacaoDeMinistro(Long membroId, com.sg.escala.EscalaData data) {
        var confirmacao = com.sg.escala.EscalaConfirmacao.builder()
                .id(99L).membro(membro(membroId, "Ministro")).nome("Ministro").build();
        return com.sg.escala.EscalaDesignacao.builder()
                .id(1L).escalaData(data).confirmacao(confirmacao).instrumento("Ministro").ordem(0).build();
    }

    @Test
    @DisplayName("Ministro designado vê apenas as próprias datas")
    void ministroVeApenasPropriasDatas() {
        var data = dataDeEscala(50L, 5L, MINISTERIO_ID);
        when(membroRepository.findById(20L)).thenReturn(Optional.of(membro(20L, "Ministro")));
        when(designacaoRepository.findByConfirmacaoMembroIdAndInstrumento(20L, "Ministro"))
                .thenReturn(List.of(designacaoDeMinistro(20L, data)));
        when(escalaService.listarMusicas(50L)).thenReturn(List.of());

        var lista = service.listarRepertorios(lider(20L));

        assertEquals(1, lista.size());
        assertEquals(50L, lista.get(0).dataId());
        assertEquals("Culto de Celebração", lista.get(0).nomeEvento());
    }

    @Test
    @DisplayName("Membro sem designação de ministro recebe lista vazia")
    void membroSemDesignacaoNaoVeNada() {
        when(membroRepository.findById(21L)).thenReturn(Optional.of(membro(21L, "Integrante")));
        when(designacaoRepository.findByConfirmacaoMembroIdAndInstrumento(21L, "Ministro"))
                .thenReturn(List.of());

        assertTrue(service.listarRepertorios(lider(21L)).isEmpty());
    }

    @Test
    @DisplayName("Ministro grava o repertório da própria data")
    void ministroGravaPropriaData() {
        var data = dataDeEscala(50L, 5L, MINISTERIO_ID);
        when(escalaDataRepository.findById(50L)).thenReturn(Optional.of(data));
        when(membroRepository.findById(20L)).thenReturn(Optional.of(membro(20L, "Ministro")));
        when(designacaoRepository.findByConfirmacaoMembroIdAndInstrumento(20L, "Ministro"))
                .thenReturn(List.of(designacaoDeMinistro(20L, data)));
        when(ministerioMembroRepository.existsByMinisterioIdAndMembroId(MINISTERIO_ID, 20L)).thenReturn(true);

        service.salvarMusicasRepertorio(50L, List.of(), lider(20L));

        org.mockito.Mockito.verify(escalaService).salvarMusicas(5L, 50L, List.of());
    }

    @Test
    @DisplayName("Ministro de outra data não altera o repertório alheio")
    void ministroNaoAlteraDataDeOutro() {
        var dataDoOutro = dataDeEscala(51L, 5L, MINISTERIO_ID);
        when(escalaDataRepository.findById(51L)).thenReturn(Optional.of(dataDoOutro));
        when(membroRepository.findById(20L)).thenReturn(Optional.of(membro(20L, "Ministro")));
        when(designacaoRepository.findByConfirmacaoMembroIdAndInstrumento(20L, "Ministro"))
                .thenReturn(List.of(designacaoDeMinistro(20L, dataDeEscala(50L, 5L, MINISTERIO_ID))));

        BusinessException erro = assertThrows(BusinessException.class,
                () -> service.salvarMusicasRepertorio(51L, List.of(), lider(20L)));

        assertTrue(erro.getMessage().contains("ministro designado"));
        org.mockito.Mockito.verify(escalaService, org.mockito.Mockito.never())
                .salvarMusicas(org.mockito.ArgumentMatchers.anyLong(),
                        org.mockito.ArgumentMatchers.anyLong(),
                        org.mockito.ArgumentMatchers.anyList());
    }

    @Test
    @DisplayName("Membro de outro ministério não altera o repertório")
    void membroDeOutroMinisterioNaoAltera() {
        var data = dataDeEscala(50L, 5L, MINISTERIO_ID);
        when(escalaDataRepository.findById(50L)).thenReturn(Optional.of(data));
        when(membroRepository.findById(22L)).thenReturn(Optional.of(membro(22L, "Visitante")));
        when(designacaoRepository.findByConfirmacaoMembroIdAndInstrumento(22L, "Ministro"))
                .thenReturn(List.of(designacaoDeMinistro(22L, data)));
        when(ministerioMembroRepository.existsByMinisterioIdAndMembroId(MINISTERIO_ID, 22L)).thenReturn(false);

        BusinessException erro = assertThrows(BusinessException.class,
                () -> service.salvarMusicasRepertorio(50L, List.of(), lider(22L)));

        assertTrue(erro.getMessage().contains("não participa do ministério"));
    }

    @Test
    @DisplayName("Pastor acessa o repertório de qualquer data")
    void pastorAcessaQualquerData() {
        var data = dataDeEscala(50L, 5L, MINISTERIO_ID);
        when(escalaDataRepository.findById(50L)).thenReturn(Optional.of(data));
        when(escalaService.listarMusicas(50L)).thenReturn(List.of());
        var pastor = Usuario.builder().id(9L).nivel(NivelAcesso.PASTOR_PRESIDENTE).build();

        var detalhe = service.buscarRepertorio(50L, pastor);

        assertEquals(50L, detalhe.resumo().dataId());
    }

    @Test
    @DisplayName("Pastor auxiliar resolve o membro pelo documento, não pelo idPessoa do cargo")
    void pastorAuxiliarResolveMembroPorDocumento() {
        // idPessoa de pastor aponta para presbiteros, não para membros
        when(membroRepository.findByDocumentoIgnoreCase("12345678900"))
                .thenReturn(List.of(membro(30L, "Pastor Auxiliar")));
        when(confirmacaoRepository.findByEscalaIdAndMembroId(5L, 30L)).thenReturn(Optional.empty());

        var pastor = Usuario.builder().id(9L).nivel(NivelAcesso.PASTOR_AUXILIAR)
                .idPessoa(99L).documento("12345678900").build();

        service.cancelarConfirmacao(5L, pastor);

        verify(confirmacaoRepository).findByEscalaIdAndMembroId(5L, 30L);
    }

    @Test
    @DisplayName("Membro comum continua resolvendo pelo idPessoa")
    void membroComumResolvePorIdPessoa() {
        when(membroRepository.findById(30L)).thenReturn(Optional.of(membro(30L, "Membro")));
        when(confirmacaoRepository.findByEscalaIdAndMembroId(5L, 30L)).thenReturn(Optional.empty());

        service.cancelarConfirmacao(5L, lider(30L));

        verify(confirmacaoRepository).findByEscalaIdAndMembroId(5L, 30L);
    }
}
