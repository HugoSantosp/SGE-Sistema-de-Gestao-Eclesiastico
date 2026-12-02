package com.sg.meuministerio;

import com.sg.escala.Escala;
import com.sg.escala.EscalaConfirmacao;
import com.sg.escala.EscalaConfirmacaoRepository;
import com.sg.escala.EscalaData;
import com.sg.escala.EscalaDataRepository;
import com.sg.escala.EscalaDesignacao;
import com.sg.escala.EscalaDesignacaoRepository;
import com.sg.escala.EscalaRepository;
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
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Isolamento do repertório: só o ministro designado para a data (ou pastor) altera.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("MeuMinistério - repertório do ministro (HTTP)")
class RepertorioMinistroEndpointsTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private MinisterioRepository ministerioRepository;
    @Autowired private MinisterioMembroRepository ministerioMembroRepository;
    @Autowired private MembroRepository membroRepository;
    @Autowired private EscalaRepository escalaRepository;
    @Autowired private EscalaDataRepository escalaDataRepository;
    @Autowired private EscalaConfirmacaoRepository confirmacaoRepository;
    @Autowired private EscalaDesignacaoRepository designacaoRepository;

    private Long ministerioId;
    private Long dataDoMinistroA;
    private Long dataDoMinistroB;
    private Long membroAId;
    private Long membroBId;
    private Long membroSemDesignacaoId;

    @BeforeEach
    void setUp() {
        designacaoRepository.deleteAll();
        confirmacaoRepository.deleteAll();
        escalaDataRepository.deleteAll();
        escalaRepository.deleteAll();
        ministerioMembroRepository.deleteAll();
        ministerioRepository.deleteAll();
        membroRepository.deleteAll();

        Ministerio ministerio = ministerioRepository.save(
                Ministerio.builder().nome("Louvor").build());
        ministerioId = ministerio.getId();

        Membro membroA = membroRepository.save(Membro.builder()
                .nome("Ministro A").documento("10000000001").situacao(StatusMembro.ATIVO).build());
        Membro membroB = membroRepository.save(Membro.builder()
                .nome("Ministro B").documento("10000000002").situacao(StatusMembro.ATIVO).build());
        Membro semDesignacao = membroRepository.save(Membro.builder()
                .nome("Sem Designação").documento("10000000003").situacao(StatusMembro.ATIVO).build());
        membroAId = membroA.getId();
        membroBId = membroB.getId();
        membroSemDesignacaoId = semDesignacao.getId();

        ministerioMembroRepository.save(MinisterioMembro.builder()
                .ministerio(ministerio).membro(membroA).papel(PapelMinisterio.INTEGRANTE).build());
        ministerioMembroRepository.save(MinisterioMembro.builder()
                .ministerio(ministerio).membro(membroB).papel(PapelMinisterio.INTEGRANTE).build());

        Escala escala = escalaRepository.save(Escala.builder()
                .titulo("Culto de Celebração")
                .ministerioId(ministerioId)
                .publicToken("tok-" + System.nanoTime())
                .aberta(true)
                .build());

        EscalaData dataA = escalaDataRepository.save(EscalaData.builder()
                .escala(escala).nomeEvento("Culto de Celebração")
                .data(LocalDate.of(2026, 12, 6)).horario(LocalTime.of(18, 0)).local("Templo").build());
        EscalaData dataB = escalaDataRepository.save(EscalaData.builder()
                .escala(escala).nomeEvento("Culto de Ensino")
                .data(LocalDate.of(2026, 12, 9)).horario(LocalTime.of(19, 30)).local("Templo").build());
        dataDoMinistroA = dataA.getId();
        dataDoMinistroB = dataB.getId();

        EscalaConfirmacao confA = confirmacaoRepository.save(EscalaConfirmacao.builder()
                .escala(escala).membro(membroA).nome("Ministro A").build());
        EscalaConfirmacao confB = confirmacaoRepository.save(EscalaConfirmacao.builder()
                .escala(escala).membro(membroB).nome("Ministro B").build());

        designacaoRepository.save(EscalaDesignacao.builder()
                .escalaData(dataA).confirmacao(confA).instrumento("Ministro").ordem(0).build());
        designacaoRepository.save(EscalaDesignacao.builder()
                .escalaData(dataB).confirmacao(confB).instrumento("Ministro").ordem(0).build());
    }

    private Authentication autenticacao(Usuario usuario) {
        return new UsernamePasswordAuthenticationToken(
                usuario, null, List.of(new SimpleGrantedAuthority("ROLE_" + usuario.getNivel().name())));
    }

    private Usuario usuario(Long id, Long membroId, NivelAcesso nivel) {
        return Usuario.builder().id(id).nome("U" + id).nivel(nivel).idPessoa(membroId).build();
    }

    @Test
    @DisplayName("Ministro vê apenas a própria data na listagem")
    void ministroVeApenasPropriaData() throws Exception {
        mockMvc.perform(get("/api/meu-ministerio/repertorios")
                        .with(authentication(autenticacao(usuario(1L, membroAId, NivelAcesso.MEMBRO)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].dataId").value(dataDoMinistroA));
    }

    @Test
    @DisplayName("Ministro grava o repertório da própria data")
    void ministroGravaPropriaData() throws Exception {
        mockMvc.perform(post("/api/meu-ministerio/repertorios/" + dataDoMinistroA + "/musicas")
                        .with(authentication(autenticacao(usuario(1L, membroAId, NivelAcesso.MEMBRO))))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("[{\"nome\":\"Oceanos\",\"artista\":\"Hillsong\",\"tom\":\"G\"}]"))
                .andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("Ministro A não grava na data do ministro B")
    void ministroNaoGravaDataDeOutro() throws Exception {
        mockMvc.perform(post("/api/meu-ministerio/repertorios/" + dataDoMinistroB + "/musicas")
                        .with(authentication(autenticacao(usuario(1L, membroAId, NivelAcesso.MEMBRO))))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("[{\"nome\":\"Invasão\"}]"))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    @DisplayName("Membro sem designação não acessa o repertório")
    void membroSemDesignacaoRecebeErro() throws Exception {
        mockMvc.perform(get("/api/meu-ministerio/repertorios/" + dataDoMinistroA)
                        .with(authentication(autenticacao(usuario(3L, membroSemDesignacaoId, NivelAcesso.MEMBRO)))))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    @DisplayName("Pastor acessa o repertório de qualquer data")
    void pastorAcessaQualquerData() throws Exception {
        mockMvc.perform(get("/api/meu-ministerio/repertorios/" + dataDoMinistroB)
                        .with(authentication(autenticacao(usuario(9L, null, NivelAcesso.PASTOR_PRESIDENTE)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resumo.dataId").value(dataDoMinistroB));
    }

    @Test
    @DisplayName("Sem autenticação o endpoint é rejeitado")
    void semAutenticacao() throws Exception {
        mockMvc.perform(get("/api/meu-ministerio/repertorios"))
                .andExpect(status().is4xxClientError());
    }
}
