package com.sg.config;

import com.sg.membros.Membro;
import com.sg.membros.MembroRepository;
import com.sg.ministerios.Ministerio;
import com.sg.ministerios.MinisterioMembro;
import com.sg.ministerios.MinisterioMembroRepository;
import com.sg.ministerios.MinisterioRepository;
import com.sg.shared.enums.DiaSemana;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Cultos fixos: cadastro em Configurações restrito a pastor e leitura pelo
 * líder de ministério no app MeuMinistério.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("Cultos fixos - endpoints e permissões")
class CultoFixoEndpointsTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private CultoFixoRepository cultoFixoRepository;
    @Autowired private MinisterioRepository ministerioRepository;
    @Autowired private MinisterioMembroRepository ministerioMembroRepository;
    @Autowired private MembroRepository membroRepository;

    private Long liderMembroId;

    @BeforeEach
    void setUp() {
        cultoFixoRepository.deleteAll();
        ministerioMembroRepository.deleteAll();
        ministerioRepository.deleteAll();
        membroRepository.deleteAll();

        Membro lider = membroRepository.save(Membro.builder()
                .nome("Líder Louvor").documento("12345678901")
                .situacao(StatusMembro.ATIVO).build());
        liderMembroId = lider.getId();

        Ministerio ministerio = ministerioRepository.save(
                Ministerio.builder().nome("Louvor").build());
        ministerioMembroRepository.save(MinisterioMembro.builder()
                .ministerio(ministerio).membro(lider).papel(PapelMinisterio.LIDER).build());
    }

    private Authentication autenticacao(Usuario usuario) {
        return new UsernamePasswordAuthenticationToken(
                usuario, null, List.of(new SimpleGrantedAuthority("ROLE_" + usuario.getNivel().name())));
    }

    private Usuario pastor() {
        return Usuario.builder().id(1L).nome("Pastor").nivel(NivelAcesso.PASTOR_PRESIDENTE).build();
    }

    private Usuario secretario() {
        return Usuario.builder().id(2L).nome("Secretário").nivel(NivelAcesso.SECRETARIO).build();
    }

    private Usuario lider() {
        return Usuario.builder().id(3L).nome("Líder Louvor")
                .nivel(NivelAcesso.MEMBRO).idPessoa(liderMembroId).build();
    }

    private String corpo(String nome, String dia, String horario) {
        return """
                {"nome":"%s","diaSemana":"%s","horario":"%s","local":"Templo","ativo":true}
                """.formatted(nome, dia, horario);
    }

    private CultoFixo salvar(String nome, DiaSemana dia, LocalTime horario, boolean ativo) {
        return cultoFixoRepository.save(CultoFixo.builder()
                .nome(nome).diaSemana(dia).horario(horario).local("Templo")
                .ativo(ativo).dataCad(LocalDate.now()).build());
    }

    @Test
    @DisplayName("Pastor cadastra culto fixo em Configurações")
    void pastorCadastra() throws Exception {
        mockMvc.perform(post("/api/config/cultos-fixos")
                        .with(authentication(autenticacao(pastor())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpo("Culto de Ensino", "QUARTA", "19:30:00")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nome").value("Culto de Ensino"))
                .andExpect(jsonPath("$.diaSemana").value("QUARTA"))
                .andExpect(jsonPath("$.igrejaId").doesNotExist());
    }

    @Test
    @DisplayName("Secretário não cadastra, mas lista")
    void secretarioNaoCadastra() throws Exception {
        mockMvc.perform(post("/api/config/cultos-fixos")
                        .with(authentication(autenticacao(secretario())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpo("Culto de Celebração", "DOMINGO", "18:00:00")))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/config/cultos-fixos")
                        .with(authentication(autenticacao(secretario()))))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Dia e horário repetidos são recusados")
    void duplicadoRecusado() throws Exception {
        salvar("Culto de Ensino", DiaSemana.QUARTA, LocalTime.of(19, 30), true);

        mockMvc.perform(post("/api/config/cultos-fixos")
                        .with(authentication(autenticacao(pastor())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(corpo("Outro nome", "QUARTA", "19:30:00")))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    @DisplayName("Líder de ministério lê os cultos fixos ativos pelo app")
    void liderLeCultosFixos() throws Exception {
        salvar("Culto de Ensino", DiaSemana.QUARTA, LocalTime.of(19, 30), true);
        salvar("Culto Antigo", DiaSemana.SEXTA, LocalTime.of(20, 0), false);

        mockMvc.perform(get("/api/meu-ministerio/cultos-fixos")
                        .with(authentication(autenticacao(lider()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].nome").value("Culto de Ensino"));
    }

    @Test
    @DisplayName("Desativar culto fixo mantém o registro")
    void desativarMantemRegistro() throws Exception {
        CultoFixo culto = salvar("Culto de Ensino", DiaSemana.QUARTA, LocalTime.of(19, 30), true);

        mockMvc.perform(patch("/api/config/cultos-fixos/" + culto.getId() + "/desativar")
                        .with(authentication(autenticacao(pastor()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ativo").value(false));

        mockMvc.perform(get("/api/config/cultos-fixos")
                        .with(authentication(autenticacao(pastor()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    @DisplayName("Sem autenticação o cadastro é rejeitado")
    void semAutenticacao() throws Exception {
        mockMvc.perform(get("/api/config/cultos-fixos"))
                .andExpect(status().is4xxClientError());
    }
}
