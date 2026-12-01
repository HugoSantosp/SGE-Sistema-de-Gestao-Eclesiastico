package com.sg.config;

import com.sg.config.dto.CultoFixoRequestDTO;
import com.sg.config.dto.CultoFixoResponseDTO;
import com.sg.shared.exceptions.BusinessException;
import com.sg.shared.exceptions.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

/**
 * Configuração dos cultos recorrentes da igreja.
 * <p>
 * Cadastrados no SGE-Administração (Configurações) e consumidos pelo app
 * MeuMinistério para gerar as datas de uma escala.
 */
@Service
public class CultoFixoService {

    private final CultoFixoRepository cultoFixoRepository;

    public CultoFixoService(CultoFixoRepository cultoFixoRepository) {
        this.cultoFixoRepository = cultoFixoRepository;
    }

    @Transactional(readOnly = true)
    public List<CultoFixoResponseDTO> listar() {
        return cultoFixoRepository.findAllByOrderByDiaSemanaAscHorarioAsc().stream()
                .map(CultoFixoResponseDTO::fromEntity)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<CultoFixoResponseDTO> listarAtivos() {
        return cultoFixoRepository.findByAtivoTrueOrderByDiaSemanaAscHorarioAsc().stream()
                .map(CultoFixoResponseDTO::fromEntity)
                .toList();
    }

    @Transactional
    public CultoFixoResponseDTO criar(CultoFixoRequestDTO dto) {
        if (cultoFixoRepository.existsByDiaSemanaAndHorario(dto.diaSemana(), dto.horario())) {
            throw new BusinessException("Já existe um culto fixo neste dia e horário.");
        }

        CultoFixo culto = CultoFixo.builder()
                .nome(dto.nome().trim())
                .diaSemana(dto.diaSemana())
                .horario(dto.horario())
                .local(dto.local().trim())
                .ativo(dto.ativo() == null || dto.ativo())
                .dataCad(LocalDate.now())
                .build();

        return CultoFixoResponseDTO.fromEntity(cultoFixoRepository.save(culto));
    }

    @Transactional
    public CultoFixoResponseDTO atualizar(Long cultoId, CultoFixoRequestDTO dto) {
        CultoFixo culto = buscar(cultoId);

        if (cultoFixoRepository.existsByDiaSemanaAndHorarioAndIdNot(
                dto.diaSemana(), dto.horario(), cultoId)) {
            throw new BusinessException("Já existe um culto fixo neste dia e horário.");
        }

        culto.setNome(dto.nome().trim());
        culto.setDiaSemana(dto.diaSemana());
        culto.setHorario(dto.horario());
        culto.setLocal(dto.local().trim());
        if (dto.ativo() != null) culto.setAtivo(dto.ativo());

        return CultoFixoResponseDTO.fromEntity(cultoFixoRepository.save(culto));
    }

    @Transactional
    public CultoFixoResponseDTO alterarAtivo(Long cultoId, boolean ativo) {
        CultoFixo culto = buscar(cultoId);
        culto.setAtivo(ativo);
        return CultoFixoResponseDTO.fromEntity(cultoFixoRepository.save(culto));
    }

    @Transactional
    public void deletar(Long cultoId) {
        cultoFixoRepository.delete(buscar(cultoId));
    }

    private CultoFixo buscar(Long cultoId) {
        return cultoFixoRepository.findById(cultoId)
                .orElseThrow(() -> new ResourceNotFoundException("Culto fixo", cultoId));
    }
}
