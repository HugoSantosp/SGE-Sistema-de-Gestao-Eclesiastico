package com.sg.tesoureiros;

import com.sg.shared.enums.NivelAcesso;
import com.sg.shared.exceptions.ResourceNotFoundException;
import com.sg.usuario.UsuarioService;
import org.springframework.stereotype.Service;
import java.time.LocalDate;
import java.util.List;

@Service
public class TesoureiroService {

    private final TesoureiroRepository tesoureiroRepository;
    private final UsuarioService usuarioService;

    public TesoureiroService(TesoureiroRepository tesoureiroRepository, UsuarioService usuarioService) {
        this.tesoureiroRepository = tesoureiroRepository;
        this.usuarioService = usuarioService;
    }

    public List<Tesoureiro> listarTodos() {
        return tesoureiroRepository.findAll();
    }

    public Tesoureiro buscarPorId(Long id) {
        return tesoureiroRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Tesoureiro", id));
    }

    public Tesoureiro salvar(Tesoureiro tesoureiro) {
        if (tesoureiro.getDataCad() == null) tesoureiro.setDataCad(LocalDate.now());
        Tesoureiro salvo = tesoureiroRepository.save(tesoureiro);
        usuarioService.criarParaCargo(salvo.getNome(), salvo.getEmail(), salvo.getDocumento(),
                NivelAcesso.TESOUREIRO, salvo.getId());
        return salvo;
    }

    public Tesoureiro atualizar(Long id, Tesoureiro tesoureiro) {
        buscarPorId(id);
        tesoureiro.setId(id);
        Tesoureiro salvo = tesoureiroRepository.save(tesoureiro);
        usuarioService.criarParaCargo(salvo.getNome(), salvo.getEmail(), salvo.getDocumento(),
                NivelAcesso.TESOUREIRO, salvo.getId());
        return salvo;
    }

    public void deletar(Long id) {
        if (!tesoureiroRepository.existsById(id))
            throw new ResourceNotFoundException("Tesoureiro", id);
        tesoureiroRepository.deleteById(id);
    }
}
