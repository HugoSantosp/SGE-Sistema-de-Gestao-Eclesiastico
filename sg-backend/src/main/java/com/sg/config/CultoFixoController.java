package com.sg.config;

import com.sg.config.dto.CultoFixoRequestDTO;
import com.sg.config.dto.CultoFixoResponseDTO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Cultos recorrentes da igreja (quarta, domingo etc.).
 * <p>
 * Cadastrados no SGE-Administração, em Configurações, e usados pelo app
 * MeuMinistério para gerar automaticamente as datas de uma escala.
 */
@RestController
@RequestMapping("/api/config/cultos-fixos")
@Tag(name = "Cultos fixos", description = "Cultos recorrentes usados na geração de datas de escala")
public class CultoFixoController {

    private final CultoFixoService cultoFixoService;

    public CultoFixoController(CultoFixoService cultoFixoService) {
        this.cultoFixoService = cultoFixoService;
    }

    @PreAuthorize("hasAnyRole('PASTOR_PRESIDENTE','PASTOR_AUXILIAR','TESOUREIRO','SECRETARIO')")
    @GetMapping
    @Operation(summary = "Listar cultos fixos")
    public ResponseEntity<List<CultoFixoResponseDTO>> listar() {
        return ResponseEntity.ok(cultoFixoService.listar());
    }

    @PreAuthorize("hasAnyRole('PASTOR_PRESIDENTE','PASTOR_AUXILIAR','TESOUREIRO','SECRETARIO')")
    @GetMapping("/ativos")
    @Operation(summary = "Listar apenas os cultos fixos ativos")
    public ResponseEntity<List<CultoFixoResponseDTO>> listarAtivos() {
        return ResponseEntity.ok(cultoFixoService.listarAtivos());
    }

    @PreAuthorize("hasAnyRole('PASTOR_PRESIDENTE','PASTOR_AUXILIAR')")
    @PostMapping
    @Operation(summary = "Cadastrar culto fixo")
    public ResponseEntity<CultoFixoResponseDTO> criar(@RequestBody @Valid CultoFixoRequestDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(cultoFixoService.criar(dto));
    }

    @PreAuthorize("hasAnyRole('PASTOR_PRESIDENTE','PASTOR_AUXILIAR')")
    @PutMapping("/{cultoId}")
    @Operation(summary = "Atualizar culto fixo")
    public ResponseEntity<CultoFixoResponseDTO> atualizar(
            @PathVariable Long cultoId,
            @RequestBody @Valid CultoFixoRequestDTO dto) {
        return ResponseEntity.ok(cultoFixoService.atualizar(cultoId, dto));
    }

    @PreAuthorize("hasAnyRole('PASTOR_PRESIDENTE','PASTOR_AUXILIAR')")
    @PatchMapping("/{cultoId}/ativar")
    @Operation(summary = "Ativar culto fixo")
    public ResponseEntity<CultoFixoResponseDTO> ativar(@PathVariable Long cultoId) {
        return ResponseEntity.ok(cultoFixoService.alterarAtivo(cultoId, true));
    }

    @PreAuthorize("hasAnyRole('PASTOR_PRESIDENTE','PASTOR_AUXILIAR')")
    @PatchMapping("/{cultoId}/desativar")
    @Operation(summary = "Desativar culto fixo")
    public ResponseEntity<CultoFixoResponseDTO> desativar(@PathVariable Long cultoId) {
        return ResponseEntity.ok(cultoFixoService.alterarAtivo(cultoId, false));
    }

    @PreAuthorize("hasAnyRole('PASTOR_PRESIDENTE','PASTOR_AUXILIAR')")
    @DeleteMapping("/{cultoId}")
    @Operation(summary = "Excluir culto fixo")
    public ResponseEntity<Void> deletar(@PathVariable Long cultoId) {
        cultoFixoService.deletar(cultoId);
        return ResponseEntity.noContent().build();
    }
}
