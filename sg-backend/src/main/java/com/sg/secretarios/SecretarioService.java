package com.sg.secretarios;

import com.sg.shared.enums.NivelAcesso;
import com.sg.shared.exceptions.ResourceNotFoundException;
import com.sg.usuario.UsuarioService;
import org.springframework.stereotype.Service;
import java.time.LocalDate;
import java.util.List;

@Service
public class SecretarioService {

    private final SecretarioRepository secretarioRepository;
    private final UsuarioService usuarioService;

    public SecretarioService(SecretarioRepository secretarioRepository, UsuarioService usuarioService) {
        this.secretarioRepository = secretarioRepository;
        this.usuarioService = usuarioService;
    }

    public List<Secretario> listarTodos() {
        return secretarioRepository.findAll();
    }

    public Secretario buscarPorId(Long id) {
        return secretarioRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Secretário", id));
    }

    public Secretario salvar(Secretario secretario) {
        if (secretario.getDataCad() == null) secretario.setDataCad(LocalDate.now());
        Secretario salvo = secretarioRepository.save(secretario);
        usuarioService.criarParaCargo(salvo.getNome(), salvo.getEmail(), salvo.getDocumento(),
                NivelAcesso.SECRETARIO, salvo.getId());
        return salvo;
    }

    public Secretario atualizar(Long id, Secretario secretario) {
        buscarPorId(id);
        secretario.setId(id);
        Secretario salvo = secretarioRepository.save(secretario);
        usuarioService.criarParaCargo(salvo.getNome(), salvo.getEmail(), salvo.getDocumento(),
                NivelAcesso.SECRETARIO, salvo.getId());
        return salvo;
    }

    public void deletar(Long id) {
        if (!secretarioRepository.existsById(id))
            throw new ResourceNotFoundException("Secretário", id);
        secretarioRepository.deleteById(id);
    }
}
