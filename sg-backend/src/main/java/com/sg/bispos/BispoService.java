package com.sg.bispos;

import com.sg.shared.exceptions.BusinessException;
import com.sg.shared.enums.NivelAcesso;
import com.sg.shared.exceptions.ResourceNotFoundException;
import com.sg.usuario.UsuarioService;
import org.springframework.stereotype.Service;
import java.time.LocalDate;
import java.util.List;

@Service
public class BispoService {

    private final BispoRepository bispoRepository;
    private final UsuarioService usuarioService;

    public BispoService(BispoRepository bispoRepository, UsuarioService usuarioService) {
        this.bispoRepository = bispoRepository;
        this.usuarioService = usuarioService;
    }

    public List<Bispo> listarTodos() {
        return bispoRepository.findBySistemaFalse();
    }

    public Bispo buscarPorId(Long id) {
        return bispoRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Bispo", id));
    }

    public Bispo salvar(Bispo bispo) {
        if (bispo.getDataCad() == null) {
            bispo.setDataCad(LocalDate.now());
        }
        Bispo salvo = bispoRepository.save(bispo);
        usuarioService.criarParaCargo(salvo.getNome(), salvo.getEmail(), salvo.getDocumento(),
                NivelAcesso.PASTOR_PRESIDENTE, salvo.getId());
        return salvo;
    }

    public Bispo atualizar(Long id, Bispo bispo) {
        Bispo existente = buscarPorId(id);
        bispo.setId(id);
        // Preserva a marcação de registro interno: o formulário não a envia.
        bispo.setSistema(existente.isSistema());
        Bispo salvo = bispoRepository.save(bispo);
        usuarioService.criarParaCargo(salvo.getNome(), salvo.getEmail(), salvo.getDocumento(),
                NivelAcesso.PASTOR_PRESIDENTE, salvo.getId());
        return salvo;
    }

    public void deletar(Long id) {
        if (!bispoRepository.existsById(id)) {
            throw new ResourceNotFoundException("Bispo", id);
        }
        bispoRepository.deleteById(id);
    }
}
