package com.sg.dashboard;

import com.sg.shared.enums.NivelAcesso;
import com.sg.usuario.Usuario;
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
 * Visão Geral no nível HTTP: um endpoint, blocos filtrados por perfil.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DisplayName("Dashboard principal - permissões por perfil")
class DashboardPrincipalEndpointsTest {

    @Autowired
    private MockMvc mockMvc;

    private Authentication autenticacao(NivelAcesso nivel) {
        Usuario usuario = Usuario.builder().id(1L).nome("Teste").nivel(nivel).build();
        return new UsernamePasswordAuthenticationToken(
                usuario, null, List.of(new SimpleGrantedAuthority("ROLE_" + nivel.name())));
    }

    @Test
    @DisplayName("Sem autenticação é rejeitado")
    void semAutenticacao() throws Exception {
        mockMvc.perform(get("/api/dashboard"))
                .andExpect(status().is4xxClientError());
    }

    @Test
    @DisplayName("Presidente recebe indicadores e financeiro")
    void presidenteRecebeTudo() throws Exception {
        mockMvc.perform(get("/api/dashboard").with(authentication(autenticacao(NivelAcesso.PASTOR_PRESIDENTE))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.perfil").value("PASTOR_PRESIDENTE"))
                .andExpect(jsonPath("$.indicadores.membrosAtivos").exists())
                .andExpect(jsonPath("$.financeiro").exists())
                .andExpect(jsonPath("$.atalhos").isArray());
    }

    @Test
    @DisplayName("Tesoureiro recebe financeiro e não recebe membros")
    void tesoureiroSemCadastros() throws Exception {
        mockMvc.perform(get("/api/dashboard").with(authentication(autenticacao(NivelAcesso.TESOUREIRO))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.financeiro").exists())
                .andExpect(jsonPath("$.indicadores.membrosAtivos").doesNotExist())
                .andExpect(jsonPath("$.indicadores.tarefasPendentes").doesNotExist());
    }

    @Test
    @DisplayName("Secretário recebe cadastros e não recebe financeiro")
    void secretarioSemFinanceiro() throws Exception {
        mockMvc.perform(get("/api/dashboard").with(authentication(autenticacao(NivelAcesso.SECRETARIO))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.financeiro").doesNotExist())
                .andExpect(jsonPath("$.indicadores.membrosAtivos").exists());
    }

    @Test
    @DisplayName("Período informado é ecoado no retorno")
    void periodoPersonalizado() throws Exception {
        mockMvc.perform(get("/api/dashboard?inicio=2026-11-01&fim=2026-11-30")
                        .with(authentication(autenticacao(NivelAcesso.SECRETARIO))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.inicio").value("2026-11-01"))
                .andExpect(jsonPath("$.fim").value("2026-11-30"));
    }

    @Test
    @DisplayName("Sem período usa o mês corrente")
    void periodoPadraoMesCorrente() throws Exception {
        mockMvc.perform(get("/api/dashboard").with(authentication(autenticacao(NivelAcesso.SECRETARIO))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.inicio").exists())
                .andExpect(jsonPath("$.fim").exists());
    }
}
