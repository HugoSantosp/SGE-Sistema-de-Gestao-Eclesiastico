package com.sg.dashboard;

import com.sg.dashboard.dto.DashboardPrincipalDTO;
import com.sg.shared.exceptions.BusinessException;
import com.sg.usuario.Usuario;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

/**
 * Dashboard principal (Visão Geral): um único endpoint que devolve os blocos
 * já filtrados pelo perfil do usuário autenticado.
 */
@RestController
@RequestMapping("/api/dashboard")
@Tag(name = "Dashboard principal", description = "Visão geral consolidada, montada conforme o perfil do usuário")
public class DashboardPrincipalController {

    private final DashboardPrincipalService dashboardService;

    public DashboardPrincipalController(DashboardPrincipalService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping
    @Operation(summary = "Visão geral do período",
            description = "Blocos sem permissão para o perfil chegam nulos; todos os valores são calculados no backend")
    public ResponseEntity<DashboardPrincipalDTO> visaoGeral(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fim,
            Authentication authentication) {

        if (authentication == null || !(authentication.getPrincipal() instanceof Usuario usuario)) {
            throw new BusinessException("Usuário não autenticado");
        }

        LocalDate hoje = LocalDate.now();
        LocalDate inicioEfetivo = inicio != null ? inicio : hoje.withDayOfMonth(1);
        LocalDate fimEfetivo = fim != null ? fim : hoje.withDayOfMonth(hoje.lengthOfMonth());

        return ResponseEntity.ok(dashboardService.montar(usuario, inicioEfetivo, fimEfetivo));
    }
}
