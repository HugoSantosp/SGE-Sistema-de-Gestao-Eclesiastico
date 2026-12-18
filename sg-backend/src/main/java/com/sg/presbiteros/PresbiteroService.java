package com.sg.presbiteros;

import com.sg.shared.enums.NivelAcesso;
import com.sg.shared.exceptions.ResourceNotFoundException;
import com.sg.usuario.UsuarioService;
import org.springframework.stereotype.Service;
import java.time.LocalDate;
import java.util.List;

@Service
public class PresbiteroService {

    private final PresbiteroRepository presbiteroRepository;
    private final UsuarioService usuarioService;

    public PresbiteroService(PresbiteroRepository presbiteroRepository, UsuarioService usuarioService) {
        this.presbiteroRepository = presbiteroRepository;
        this.usuarioService = usuarioService;
    }

    public List<Presbitero> listarTodos() {
        return presbiteroRepository.findAll();
    }

    public Presbitero buscarPorId(Long id) {
        return presbiteroRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Presbítero", id));
    }

    public Presbitero salvar(Presbitero presbitero) {
        if (presbitero.getDataCad() == null) presbitero.setDataCad(LocalDate.now());
        Presbitero salvo = presbiteroRepository.save(presbitero);
        usuarioService.criarParaCargo(salvo.getNome(), salvo.getEmail(), salvo.getDocumento(),
                NivelAcesso.PASTOR_AUXILIAR, salvo.getId());
        return salvo;
    }

    public Presbitero atualizar(Long id, Presbitero presbitero) {
        buscarPorId(id);
        presbitero.setId(id);
        Presbitero salvo = presbiteroRepository.save(presbitero);
        usuarioService.criarParaCargo(salvo.getNome(), salvo.getEmail(), salvo.getDocumento(),
                NivelAcesso.PASTOR_AUXILIAR, salvo.getId());
        return salvo;
    }

    public void deletar(Long id) {
        if (!presbiteroRepository.existsById(id))
            throw new ResourceNotFoundException("Presbítero", id);
        presbiteroRepository.deleteById(id);
    }
}
