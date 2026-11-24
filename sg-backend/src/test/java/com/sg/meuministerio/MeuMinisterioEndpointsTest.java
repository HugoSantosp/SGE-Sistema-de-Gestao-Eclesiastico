package com.sg.meuministerio;

import com.sg.membros.Membro;
import com.sg.membros.MembroRepository;
import com.sg.ministerios.Ministerio;
import com.sg.ministerios.MinisterioMembro;
import com.sg.ministerios.MinisterioMembroRepository;
import com.sg.ministerios.MinisterioRepository;
import com.sg.shared.enums.NivelAcesso;
import com.sg.shared.enums.PapelMinisterio;
import com.sg.shared.enums.StatusMembro;
import com.sg.usuario.Usuario;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Verifica no nível HTTP que o líder de ministério consegue listar os membros
 * disponíveis pelo endpoint do próprio app, sem depender de GET /api/membros
 * (restrito a pastor/secretário).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("MeuMinistério - membros disponíveis (HTTP)")
class MeuMinisterioEndpointsTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private MinisterioRepository ministerioRepository;
    @Autowired private MinisterioMembroRepository ministerioMembroRepository;
    @Autowired private MembroRepository membroRepository;

    private Long ministerioId;
    private Long liderMembroId;
    private Long disponivelId;
    private Long jaVinculadoId;

    @BeforeEach
    void setUp() {
        ministerioMembroRepository.deleteAll();
        ministerioRepository.deleteAll();
        membroRepository.deleteAll();

        Ministerio ministerio = ministerioRepository.save(
                Ministerio.builder().nome("Mídia e Tecnologia").build());
        ministerioId = ministerio.getId();

        Membro lider = membroRepository.save(Membro.builder()
                .nome("Líder Teste").documento("11122233344").situacao(StatusMembro.ATIVO).build());
        liderMembroId = lider.getId();

        Membro jaVinculado = membroRepository.save(Membro.builder()
                .nome("Já Vinculado").documento("55566677788").situacao(StatusMembro.ATIVO).build());
        jaVinculadoId = jaVinculado.getId();

        Membro disponivel = membroRepository.save(Membro.builder()
                .nome("Disponível Teste").documento("99988877766").situacao(StatusMembro.ATIVO).build());
        disponivelId = disponivel.getId();

        ministerioMembroRepository.save(MinisterioMembro.builder()
                .ministerio(ministerio).membro(lider).papel(PapelMinisterio.LIDER).build());
        ministerioMembroRepository.save(MinisterioMembro.builder()
                .ministerio(ministerio).membro(jaVinculado).papel(PapelMinisterio.INTEGRANTE).build());
    }

    private Authentication autenticacao(Usuario usuario) {
        return new UsernamePasswordAuthenticationToken(
                usuario, null, List.of(new SimpleGrantedAuthority("ROLE_" + usuario.getNivel().name())));
    }

    private Usuario lider() {
        return Usuario.builder().id(1L).nome("Líder Teste")
                .nivel(NivelAcesso.MEMBRO).idPessoa(liderMembroId).build();
    }

    @Test
    @DisplayName("Líder lista os membros disponíveis pelo endpoint do app")
    void liderListaDisponiveis() throws Exception {
        mockMvc.perform(get("/api/meu-ministerio/ministerios/" + ministerioId + "/membros-disponiveis")
                        .with(authentication(autenticacao(lider()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(disponivelId))
                .andExpect(jsonPath("$[0].nome").value("Disponível Teste"));
    }

    @Test
    @DisplayName("O mesmo líder continua sem acesso à listagem completa de membros")
    void liderNaoAcessaListagemCompleta() throws Exception {
        mockMvc.perform(get("/api/membros").with(authentication(autenticacao(lider()))))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Pastor também consulta a lista de disponíveis")
    void pastorListaDisponiveis() throws Exception {
        Usuario pastor = Usuario.builder().id(2L).nome("Pastor")
                .nivel(NivelAcesso.PASTOR_PRESIDENTE).build();

        mockMvc.perform(get("/api/meu-ministerio/ministerios/" + ministerioId + "/membros-disponiveis")
                        .with(authentication(autenticacao(pastor))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    @DisplayName("Quem não é líder do ministério recebe 422")
    void naoLiderRecebeErro() throws Exception {
        Usuario integrante = Usuario.builder().id(3L).nome("Integrante")
                .nivel(NivelAcesso.MEMBRO).idPessoa(jaVinculadoId).build();

        mockMvc.perform(get("/api/meu-ministerio/ministerios/" + ministerioId + "/membros-disponiveis")
                        .with(authentication(autenticacao(integrante))))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    @DisplayName("Sem autenticação o endpoint é rejeitado")
    void semAutenticacao() throws Exception {
        mockMvc.perform(get("/api/meu-ministerio/ministerios/" + ministerioId + "/membros-disponiveis"))
                .andExpect(status().is4xxClientError());
    }
}
