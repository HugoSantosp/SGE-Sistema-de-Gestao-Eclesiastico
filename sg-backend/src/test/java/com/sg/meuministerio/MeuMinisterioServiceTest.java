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
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private com.sg.config.CultoFixoRepository cultoFixoRepository;

    private MeuMinisterioService service;

    private static final Long MINISTERIO_ID = 7L;

    @BeforeEach
    void setUp() {
        service = new MeuMinisterioService(
                ministerioRepository, ministerioMembroRepository, membroRepository,
                escalaRepository, escalaDataRepository, confirmacaoRepository,
                escalaService, escalaConflitoService, usuarioRepository, passwordEncoder, cultoFixoRepository);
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
}
