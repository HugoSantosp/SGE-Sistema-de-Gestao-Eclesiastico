package com.sg.publico;

import com.sg.bispos.Bispo;
import com.sg.bispos.BispoRepository;
import com.sg.presbiteros.Presbitero;
import com.sg.presbiteros.PresbiteroRepository;
import com.sg.shared.enums.NivelAcesso;
import com.sg.usuario.Usuario;
import com.sg.usuario.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Lista pública de liderança: a mesma pessoa pode estar cadastrada em mais de
 * uma origem (usuário com cargo pastoral, bispos, presbíteros) e não pode
 * aparecer repetida na seção "Nossos Pastores" do site.
 */
@DisplayName("Liderança pública - deduplicação")
class PublicControllerTest {

    private UsuarioRepository usuarioRepository;
    private BispoRepository bispoRepository;
    private PresbiteroRepository presbiteroRepository;
    private PublicController controller;

    @BeforeEach
    void setUp() {
        usuarioRepository = mock(UsuarioRepository.class);
        bispoRepository = mock(BispoRepository.class);
        presbiteroRepository = mock(PresbiteroRepository.class);
        controller = new PublicController(
                null, usuarioRepository, bispoRepository, presbiteroRepository,
                null, null, null, null, null);
    }

    @Test
    @DisplayName("pessoa cadastrada como pastor e como bispo aparece uma única vez")
    void deduplicaMesmaPessoaEmOrigensDiferentes() {
        when(usuarioRepository.findByNivelIn(any())).thenReturn(List.of(
                usuario("Jorge Luiz dos Santos Magalhães", "jorge@icertag.com.br", NivelAcesso.PASTOR_PRESIDENTE)));
        when(bispoRepository.findBySistemaFalse()).thenReturn(List.of(
                bispo("Jorge Luiz dos Santos Magalhães", "jorge@icertag.com.br")));
        when(presbiteroRepository.findAll()).thenReturn(List.of());

        var corpo = controller.pastores().getBody();

        assertThat(corpo).hasSize(1);
        assertThat(corpo.get(0)).containsEntry("cargo", "Pastor Presidente");
    }

    @Test
    @DisplayName("nome com acento, caixa e espaço extra também é deduplicado")
    void deduplicaNomeNormalizado() {
        when(usuarioRepository.findByNivelIn(any())).thenReturn(List.of());
        when(bispoRepository.findBySistemaFalse()).thenReturn(List.of(
                bispo("Íris Gonçalves Magalhães ", "iris@icertag.com.br")));
        when(presbiteroRepository.findAll()).thenReturn(List.of(
                presbitero("iris  goncalves magalhaes", "iris2@icertag.com.br")));

        var corpo = controller.pastores().getBody();

        assertThat(corpo).hasSize(1);
        assertThat(corpo.get(0)).containsEntry("cargo", "Bispo");
    }

    @Test
    @DisplayName("presbítero sem registro em outra origem continua na lista")
    void mantemPresbiteroSemDuplicata() {
        when(usuarioRepository.findByNivelIn(any())).thenReturn(List.of());
        when(bispoRepository.findBySistemaFalse()).thenReturn(List.of());
        when(presbiteroRepository.findAll()).thenReturn(List.of(
                presbitero("Ana Lucia da Silva", "ana@icertag.com.br")));

        var corpo = controller.pastores().getBody();

        assertThat(corpo).hasSize(1);
        assertThat(corpo.get(0)).containsEntry("cargo", "Presbítero");
    }

    @Test
    @DisplayName("conta administrativa do Super ADM não aparece")
    void removeSuperAdm() {
        when(usuarioRepository.findByNivelIn(any())).thenReturn(List.of(
                usuario("Super ADM", "admin@sge.com", NivelAcesso.PASTOR_PRESIDENTE)));
        when(bispoRepository.findBySistemaFalse()).thenReturn(List.of());
        when(presbiteroRepository.findAll()).thenReturn(List.of());

        assertThat(controller.pastores().getBody()).isEmpty();
    }

    private Usuario usuario(String nome, String email, NivelAcesso nivel) {
        return Usuario.builder().nome(nome).email(email).nivel(nivel).build();
    }

    private Bispo bispo(String nome, String email) {
        return Bispo.builder().nome(nome).email(email).build();
    }

    private Presbitero presbitero(String nome, String email) {
        return Presbitero.builder().nome(nome).email(email).build();
    }
}
