package com.sg.usuario;

import com.sg.bispos.Bispo;
import com.sg.bispos.BispoRepository;
import com.sg.membros.Membro;
import com.sg.membros.MembroRepository;
import com.sg.ministerios.MinisterioMembroRepository;
import com.sg.presbiteros.Presbitero;
import com.sg.presbiteros.PresbiteroRepository;
import com.sg.secretarios.Secretario;
import com.sg.secretarios.SecretarioRepository;
import com.sg.shared.enums.NivelAcesso;
import com.sg.shared.enums.StatusMembro;
import com.sg.shared.exceptions.BusinessException;
import com.sg.shared.exceptions.ResourceNotFoundException;
import com.sg.tesoureiros.Tesoureiro;
import com.sg.tesoureiros.TesoureiroRepository;
import com.sg.usuario.dto.UsuarioRequestDTO;
import com.sg.usuario.dto.UsuarioResponseDTO;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
public class UsuarioService implements UserDetailsService {

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final TesoureiroRepository tesoureiroRepository;
    private final PresbiteroRepository presbiteroRepository;
    private final SecretarioRepository secretarioRepository;
    private final BispoRepository bispoRepository;
    private final MembroRepository membroRepository;
    private final MinisterioMembroRepository ministerioMembroRepository;

    public UsuarioService(UsuarioRepository usuarioRepository,
                          PasswordEncoder passwordEncoder,
                          TesoureiroRepository tesoureiroRepository,
                          PresbiteroRepository presbiteroRepository,
                          SecretarioRepository secretarioRepository,
                          BispoRepository bispoRepository,
                          MembroRepository membroRepository,
                          MinisterioMembroRepository ministerioMembroRepository) {
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
        this.tesoureiroRepository = tesoureiroRepository;
        this.presbiteroRepository = presbiteroRepository;
        this.secretarioRepository = secretarioRepository;
        this.bispoRepository = bispoRepository;
        this.membroRepository = membroRepository;
        this.ministerioMembroRepository = ministerioMembroRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        return usuarioRepository.findByEmail(email)
                .orElseThrow(() -> new UsernameNotFoundException("Usuário não encontrado: " + email));
    }

    @Transactional(readOnly = true)
    public List<Usuario> listarTodos() {
        return usuarioRepository.findAll();
    }

    @Transactional(readOnly = true)
    public Usuario buscarPorId(Long id) {
        return usuarioRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário", id));
    }

    private static final String SENHA_TEMPORARIA = "12345678";

    /** Níveis que também são membros da igreja e por isso ganham registro em {@code membros}. */
    private static final List<NivelAcesso> NIVEIS_COM_MEMBRO = List.of(
            NivelAcesso.PASTOR_PRESIDENTE,
            NivelAcesso.PASTOR_AUXILIAR,
            NivelAcesso.TESOUREIRO,
            NivelAcesso.SECRETARIO);

    /**
     * Impede dois usuários com o mesmo documento.
     *
     * A comparação ignora pontuação (123.456.789-00 == 12345678900), porque o mesmo
     * CPF digitado de formas diferentes passaria pela checagem. Documento vazio não
     * é validado: o campo é opcional.
     */
    private void validarDocumentoUnico(Usuario usuario) {
        String documento = normalizarDocumento(usuario.getDocumento());
        if (documento.isEmpty()) {
            return;
        }
        boolean duplicado = usuario.getId() == null
                ? usuarioRepository.existsByDocumento(documento)
                : usuarioRepository.existsByDocumentoAndIdNot(documento, usuario.getId());
        if (duplicado) {
            throw new BusinessException("Já existe um usuário cadastrado com este documento.");
        }
        usuario.setDocumento(documento);
    }

    private String normalizarDocumento(String documento) {
        return documento == null ? "" : documento.replaceAll("[^0-9A-Za-z]", "");
    }

    @Transactional
    public Usuario salvar(Usuario usuario) {
        // Detecta se é uma atualização (já tem ID no banco)
        boolean isNew = usuario.getId() == null;
        validarDocumentoUnico(usuario);
        boolean senhaInformada = usuario.getSenha() != null && !usuario.getSenha().isBlank();
        NivelAcesso nivelAnterior = null;
        if (!isNew) {
            Usuario usuarioExistente = usuarioRepository.findById(usuario.getId()).orElse(null);
            if (usuarioExistente != null) {
                nivelAnterior = usuarioExistente.getNivel();
                usuario.setSenhaTemporaria(usuarioExistente.isSenhaTemporaria());
                if (!senhaInformada) {
                    usuario.setSenha(usuarioExistente.getSenha());
                }
                // Documento em branco na edição mantém o valor atual: o campo é
                // opcional e limpar a caixa não deve apagar o vínculo existente.
                if (usuario.getDocumento() == null || usuario.getDocumento().isBlank()) {
                    usuario.setDocumento(usuarioExistente.getDocumento());
                }
            }
        }

        if (isNew) {
            // Novo usuário: sempre define senha temporária
            usuario.setSenha(passwordEncoder.encode(SENHA_TEMPORARIA));
            usuario.setSenhaTemporaria(true);
        } else if (senhaInformada) {
            // Atualização: SOMENTE codifica a senha se foi informada uma nova (texto puro)
            usuario.setSenha(passwordEncoder.encode(usuario.getSenha()));
            // Se era temporária, marca como não-temporária
            if (usuario.isSenhaTemporaria()) {
                usuario.setSenhaTemporaria(false);
            }
        }
        // Se a senha é null ou vazia em atualização, não faz nada (mantém a anterior)

        Usuario saved = usuarioRepository.save(usuario);

        // Sincroniza com a tabela de cargo correspondente
        if (nivelAnterior != null && nivelAnterior != usuario.getNivel()) {
            // Role mudou — remove o registro do cargo anterior
            removerCargo(saved, nivelAnterior);
        }
        criarOuAtualizarCargo(saved);

        return saved;
    }

    /**
     * Cria o usuário de acesso a partir de um registro de cargo (bispo, presbítero,
     * tesoureiro ou secretário). É o caminho inverso de {@link #criarOuAtualizarCargo}:
     * aqui o cargo já existe e o usuário é que precisa nascer.
     *
     * <p>Quando já existe usuário com o e-mail informado, apenas vincula o
     * {@code idPessoa} e ajusta o nível — não recria nem troca a senha, para não
     * derrubar o acesso de quem já usa o sistema. Usuário novo nasce com a senha
     * temporária padrão e a flag {@code senhaTemporaria} ligada.
     *
     * @return o usuário criado ou vinculado, ou {@code null} quando o cargo não tem e-mail
     */
    @Transactional
    public Usuario criarParaCargo(String nome, String email, String documento,
                                  NivelAcesso nivel, Long pessoaId) {
        if (email == null || email.isBlank()) {
            return null;
        }
        String emailNormalizado = email.trim();
        Usuario existente = usuarioRepository.findByEmail(emailNormalizado).orElse(null);

        if (existente != null) {
            boolean alterou = false;
            if (pessoaId != null && !pessoaId.equals(existente.getIdPessoa())) {
                existente.setIdPessoa(pessoaId);
                alterou = true;
            }
            if (existente.getNivel() != nivel) {
                existente.setNivel(nivel);
                alterou = true;
            }
            Usuario salvo = alterou ? usuarioRepository.save(existente) : existente;
            garantirMembroDoCargo(salvo);
            return salvo;
        }

        String documentoNormalizado = normalizarDocumento(documento);
        if (!documentoNormalizado.isEmpty() && usuarioRepository.existsByDocumento(documentoNormalizado)) {
            // Documento já pertence a outro usuário: não bloqueia o cadastro do cargo,
            // apenas deixa o campo vazio neste usuário novo.
            documentoNormalizado = null;
        }

        Usuario novo = Usuario.builder()
                .nome(nome)
                .email(emailNormalizado)
                .documento(documentoNormalizado)
                .senha(passwordEncoder.encode(SENHA_TEMPORARIA))
                .senhaTemporaria(true)
                .nivel(nivel)
                .idPessoa(pessoaId)
                .tokenVersion(0L)
                .build();
        Usuario salvo = usuarioRepository.save(novo);
        garantirMembroDoCargo(salvo);
        return salvo;
    }

    /**
     * Garante que quem tem cargo de acesso também exista na tabela de membros.
     *
     * <p>Pastores, tesoureiros e secretários são membros da igreja com cargos
     * diferentes. O Meu Ministério vincula pessoas a ministérios e as designa em
     * escalas pela tabela {@code membros}; sem esse registro o usuário não aparece
     * na lista de membros disponíveis nem consegue confirmar disponibilidade.
     * O vínculo é feito pelo documento, a mesma chave canônica usada no restante
     * do sistema. O cargo não é preenchido aqui: fica para quem administra o
     * cadastro de membros.
     *
     * @return {@code true} quando um registro novo de membro foi criado
     */
    private boolean garantirMembroDoCargo(Usuario usuario) {
        if (!NIVEIS_COM_MEMBRO.contains(usuario.getNivel())) {
            return false;
        }
        String documento = usuario.getDocumento() == null ? "" : usuario.getDocumento().trim();
        Optional<Membro> existente = documento.isEmpty()
                ? buscarMembroSemDocumentoPorNome(usuario.getNome())
                : membroRepository.findByDocumentoIgnoreCase(documento).stream()
                        .findFirst()
                        .or(() -> membroRepository
                                .findByDocumentoIgnoreCase(normalizarDocumento(documento)).stream()
                                .findFirst());
        Membro membro = existente.orElseGet(() -> Membro.builder()
                .situacao(StatusMembro.ATIVO)
                .dataCad(LocalDate.now())
                .build());
        membro.setNome(usuario.getNome());
        if (!documento.isEmpty()) {
            membro.setDocumento(documento);
        }
        membroRepository.save(membro);
        return existente.isEmpty();
    }

    /**
     * Localiza membro sem documento pelo nome, para reconciliar cargos cadastrados
     * antes de o documento existir no usuário.
     *
     * <p>A busca ignora maiúsculas e espaços nas pontas e considera apenas registros
     * sem documento, para nunca fundir duas pessoas diferentes que tenham documento
     * próprio. Quando o documento for preenchido depois, o vínculo passa a ser por ele.
     */
    private Optional<Membro> buscarMembroSemDocumentoPorNome(String nome) {
        String alvo = nome == null ? "" : nome.trim();
        if (alvo.isEmpty()) {
            return Optional.empty();
        }
        return membroRepository.findAll().stream()
                .filter(m -> m.getDocumento() == null || m.getDocumento().isBlank())
                .filter(m -> m.getNome() != null && m.getNome().trim().equalsIgnoreCase(alvo))
                .findFirst();
    }

    /**
     * Reconcilia usuários com cargo já cadastrados antes da criação automática de membros.
     *
     * <p>Pastores, tesoureiros e secretários antigos têm usuário, mas não têm registro
     * em {@code membros}, então não aparecem na lista de membros disponíveis do Meu
     * Ministério. Este método é idempotente: pode rodar quantas vezes for chamado sem
     * duplicar registros.
     *
     * @return quantidade de registros de membro criados nesta execução
     */
    @Transactional
    public int reconciliarMembrosDosCargos() {
        List<Usuario> usuarios = usuarioRepository.findByNivelIn(NIVEIS_COM_MEMBRO);
        int criados = 0;
        for (Usuario usuario : usuarios) {
            if (garantirMembroDoCargo(usuario)) {
                criados++;
            }
        }
        return criados;
    }

    /**
     * Mantido para compatibilidade: reconcilia apenas pastores.
     *
     * @deprecated use {@link #reconciliarMembrosDosCargos()}, que cobre também
     *             tesoureiros e secretários.
     */
    @Deprecated
    @Transactional
    public int reconciliarMembrosDosPastores() {
        List<Usuario> pastores = usuarioRepository.findByNivelIn(
                List.of(NivelAcesso.PASTOR_PRESIDENTE, NivelAcesso.PASTOR_AUXILIAR));
        int criados = 0;
        for (Usuario pastor : pastores) {
            if (garantirMembroDoCargo(pastor)) {
                criados++;
            }
        }
        return criados;
    }

    @Transactional
    public Usuario resetarSenha(Long id) {
        Usuario usuario = usuarioRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário", id));

        usuario.setSenha(passwordEncoder.encode(SENHA_TEMPORARIA));
        usuario.setSenhaTemporaria(true);

        return usuarioRepository.save(usuario);
    }

    @Transactional
    public void deletar(Long id) {
        Usuario usuario = usuarioRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário", id));

        // Remove o registro de cargo correspondente antes de deletar
        removerCargo(usuario, usuario.getNivel());

        usuarioRepository.deleteById(id);
    }

    // ===== Métodos privados de sincronização =====

    private void criarOuAtualizarCargo(Usuario u) {
        Long pessoaId = null;

        switch (u.getNivel()) {
            case TESOUREIRO -> {
                Tesoureiro t = tesoureiroRepository.findByEmail(u.getEmail())
                        .orElse(new Tesoureiro());
                t.setNome(u.getNome());
                t.setEmail(u.getEmail());
                t.setDocumento(u.getDocumento());
                if (t.getId() == null) t.setDataCad(LocalDate.now());
                t = tesoureiroRepository.save(t);
                pessoaId = t.getId();
            }
            case PASTOR_AUXILIAR -> {
                Presbitero p = presbiteroRepository.findByEmail(u.getEmail())
                        .orElse(new Presbitero());
                p.setNome(u.getNome());
                p.setEmail(u.getEmail());
                p.setDocumento(u.getDocumento());
                if (p.getId() == null) p.setDataCad(LocalDate.now());
                p = presbiteroRepository.save(p);
                pessoaId = p.getId();
            }
            case SECRETARIO -> {
                Secretario s = secretarioRepository.findByEmail(u.getEmail())
                        .orElse(new Secretario());
                s.setNome(u.getNome());
                s.setEmail(u.getEmail());
                s.setDocumento(u.getDocumento());
                if (s.getId() == null) s.setDataCad(LocalDate.now());
                s = secretarioRepository.save(s);
                pessoaId = s.getId();
            }
            case PASTOR_PRESIDENTE -> {
                Bispo b = bispoRepository.findByEmail(u.getEmail())
                        .orElse(new Bispo());
                b.setNome(u.getNome());
                b.setEmail(u.getEmail());
                b.setDocumento(u.getDocumento());
                if (b.getId() == null) b.setDataCad(LocalDate.now());
                b = bispoRepository.save(b);
                pessoaId = b.getId();
            }
            case MEMBRO -> {
                // Usuário MEMBRO é sincronizado com a tabela de membros (vínculo por documento)
                Membro m = membroRepository.findByDocumento(u.getDocumento())
                        .orElse(Membro.builder()
                                .nome(u.getNome())
                                .documento(u.getDocumento())
                                .situacao(StatusMembro.ATIVO)
                                .dataCad(LocalDate.now())
                                .build());
                m.setNome(u.getNome());
                m.setDocumento(u.getDocumento());
                if (m.getId() == null) m.setDataCad(LocalDate.now());
                m = membroRepository.save(m);
                pessoaId = m.getId();
            }
        }

        // Vincula o idPessoa do Usuário ao registro do cargo criado
        if (pessoaId != null && !pessoaId.equals(u.getIdPessoa())) {
            u.setIdPessoa(pessoaId);
            usuarioRepository.save(u);
        }
    }

    private void removerCargo(Usuario usuario, NivelAcesso nivel) {
        switch (nivel) {
            case TESOUREIRO ->
                tesoureiroRepository.findByEmail(usuario.getEmail()).ifPresent(tesoureiroRepository::delete);
            case PASTOR_AUXILIAR ->
                presbiteroRepository.findByEmail(usuario.getEmail()).ifPresent(presbiteroRepository::delete);
            case SECRETARIO ->
                secretarioRepository.findByEmail(usuario.getEmail()).ifPresent(secretarioRepository::delete);
            case PASTOR_PRESIDENTE ->
                bispoRepository.findByEmail(usuario.getEmail()).ifPresent(bispoRepository::delete);
            case MEMBRO -> {
                // Não apaga o Membro (ele tem histórico próprio: escalas, confirmações);
                // apenas remove os vínculos com ministérios.
                membroRepository.findByDocumento(usuario.getDocumento())
                        .ifPresent(m -> ministerioMembroRepository.deleteByMembroId(m.getId()));
            }
        }
    }

    // ===== Conversão DTO =====

    /**
     * Converte um Usuario para UsuarioResponseDTO.
     * Garante que senha e informações sensíveis nunca são expostas.
     */
    public UsuarioResponseDTO entityToDTO(Usuario usuario) {
        return new UsuarioResponseDTO(
                usuario.getId(),
                usuario.getNome(),
                usuario.getDocumento(),
                usuario.getEmail(),
                usuario.getNivel(),
                usuario.getFoto()
        );
    }

    /**
     * Converte um UsuarioRequestDTO para Usuario.
     * A senha não é codificada aqui — será codificada no método salvar().
     */
    public Usuario dtoToEntity(UsuarioRequestDTO dto) {
        return Usuario.builder()
                .nome(dto.nome())
                .documento(dto.documento())
                .email(dto.email())
                .senha(dto.senha())
                .nivel(dto.nivel())
                .idPessoa(dto.idPessoa())
                .foto(dto.foto())
                .build();
    }

    /**
     * Lista todos os usuários como DTOs (sem expor senhas).
     */
    @Transactional(readOnly = true)
    public List<UsuarioResponseDTO> listarTodosDTO() {
        return listarTodos().stream()
                .map(this::entityToDTO)
                .collect(Collectors.toList());
    }

    /**
     * Busca um usuário por ID e retorna como DTO (sem expor senha).
     */
    @Transactional(readOnly = true)
    public UsuarioResponseDTO buscarPorIdDTO(Long id) {
        Usuario usuario = buscarPorId(id);
        return entityToDTO(usuario);
    }
}
