package com.sg.meuministerio;

import com.sg.escala.Escala;
import com.sg.escala.EscalaConfirmacao;
import com.sg.escala.EscalaConfirmacaoRepository;
import com.sg.escala.EscalaConflitoService;
import com.sg.escala.EscalaData;
import com.sg.escala.EscalaDataRepository;
import com.sg.escala.EscalaRepository;
import com.sg.escala.EscalaService;
import com.sg.escala.dto.EscalaConflitoDTO;
import com.sg.escala.dto.EscalaConfirmacaoResponseDTO;
import com.sg.escala.dto.EscalaDataDTO;
import com.sg.escala.dto.EscalaDesignacaoRequestDTO;
import com.sg.escala.dto.EscalaDetalhadaResponseDTO;
import com.sg.escala.dto.EscalaMusicaDTO;
import com.sg.escala.dto.EscalaRequestDTO;
import com.sg.escala.dto.EscalaResponseDTO;
import com.sg.membros.Membro;
import com.sg.membros.MembroRepository;
import com.sg.config.CultoFixo;
import com.sg.meuministerio.dto.AdicionarMembroRequestDTO;
import com.sg.meuministerio.dto.GerarDatasRequestDTO;
import com.sg.meuministerio.dto.MembroDisponivelDTO;
import com.sg.meuministerio.dto.MembroMinisterioDTO;
import com.sg.meuministerio.dto.MinisterioDoUsuarioDTO;
import com.sg.meuministerio.dto.PreviaDatasResponseDTO;
import com.sg.meuministerio.dto.RepertorioDetalheDTO;
import com.sg.meuministerio.dto.RepertorioResumoDTO;
import com.sg.ministerios.MinisterioMembro;
import com.sg.ministerios.MinisterioMembroRepository;
import com.sg.ministerios.MinisterioRepository;
import com.sg.shared.enums.DiaSemana;
import com.sg.shared.enums.NivelAcesso;
import com.sg.shared.enums.PapelMinisterio;
import com.sg.shared.exceptions.BusinessException;
import com.sg.shared.exceptions.ResourceNotFoundException;
import com.sg.usuario.Usuario;
import com.sg.usuario.UsuarioRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Serviço do app "MeuMinisterio" (estilo Voluts).
 * <p>
 * O usuário do SGE tem papéis COMPOSTOS:
 * - Papel global na igreja ({@link NivelAcesso}) — cargo eclesiástico/administrativo.
 * - Papéis por ministério ({@link PapelMinisterio}) — um em cada vínculo {@link MinisterioMembro}.
 * <p>
 * Permissões:
 * - PASTOR_PRESIDENTE / PASTOR_AUXILIAR: acesso ampliado — enxergam e gerenciam todos os ministérios.
 *   Além disso, mantêm seus vínculos de ministério (ex.: pastor que continua líder do Louvor).
 * - Qualquer usuário com idPessoa: participa dos ministérios onde possui vínculo (LIDER, INTEGRANTE,
 *   MUSICO, VOCALISTA, BACKING_VOCAL, TECNICO, OPERADOR, INTERCESSOR, RECEPCAO, FACILITADOR).
 *   Líder gerencia membros e monta escalas; os demais papéis confirmam disponibilidade e veem escalas.
 */
@Service
public class MeuMinisterioService {

    private final MinisterioRepository ministerioRepository;
    private final MinisterioMembroRepository ministerioMembroRepository;
    private final MembroRepository membroRepository;
    private final EscalaRepository escalaRepository;
    private final EscalaDataRepository escalaDataRepository;
    private final EscalaConfirmacaoRepository confirmacaoRepository;
    private final EscalaService escalaService;
    private final EscalaConflitoService escalaConflitoService;
    private final UsuarioRepository usuarioRepository;
    private final com.sg.usuario.UsuarioService usuarioService;
    private final PasswordEncoder passwordEncoder;
    private final com.sg.config.CultoFixoRepository cultoFixoRepository;
    private final com.sg.escala.EscalaDesignacaoRepository designacaoRepository;

    private static final String SENHA_TEMPORARIA = "12345678";
    private static final String INSTRUMENTO_MINISTRO = "Ministro";

    public MeuMinisterioService(MinisterioRepository ministerioRepository,
                                MinisterioMembroRepository ministerioMembroRepository,
                                MembroRepository membroRepository,
                                EscalaRepository escalaRepository,
                                EscalaDataRepository escalaDataRepository,
                                EscalaConfirmacaoRepository confirmacaoRepository,
                                EscalaService escalaService,
                                EscalaConflitoService escalaConflitoService,
                                UsuarioRepository usuarioRepository,
                                com.sg.usuario.UsuarioService usuarioService,
                                PasswordEncoder passwordEncoder,
                                com.sg.config.CultoFixoRepository cultoFixoRepository,
                                com.sg.escala.EscalaDesignacaoRepository designacaoRepository) {
        this.ministerioRepository = ministerioRepository;
        this.ministerioMembroRepository = ministerioMembroRepository;
        this.membroRepository = membroRepository;
        this.escalaRepository = escalaRepository;
        this.escalaDataRepository = escalaDataRepository;
        this.confirmacaoRepository = confirmacaoRepository;
        this.escalaService = escalaService;
        this.escalaConflitoService = escalaConflitoService;
        this.usuarioRepository = usuarioRepository;
        this.usuarioService = usuarioService;
        this.passwordEncoder = passwordEncoder;
        this.cultoFixoRepository = cultoFixoRepository;
        this.designacaoRepository = designacaoRepository;
    }

    // ===== MINISTÉRIOS DO USUÁRIO =====

    /** Ministérios visíveis ao usuário (todos para pastor; vínculos para os demais). */
    @Transactional(readOnly = true)
    public List<MinisterioDoUsuarioDTO> listarMeusMinisterios(Usuario usuario) {
        if (isAcessoAmpliado(usuario)) {
            // Pastor enxerga todos os ministérios; papel real quando possui vínculo (papéis compostos).
            Map<Long, PapelMinisterio> papeisPorMinisterio = papeisDoUsuario(usuario);
            return ministerioRepository.findAll().stream()
                    .map(m -> new MinisterioDoUsuarioDTO(
                            m.getId(), m.getNome(), m.getDescricao(), m.getFoto(),
                            papeisPorMinisterio.get(m.getId())))
                    .toList();
        }
        Long membroId = membroDoUsuario(usuario).map(Membro::getId).orElse(null);
        if (membroId == null) return List.of();
        return ministerioMembroRepository.findByMembroId(membroId).stream()
                .map(v -> new MinisterioDoUsuarioDTO(
                        v.getMinisterio().getId(),
                        v.getMinisterio().getNome(),
                        v.getMinisterio().getDescricao(),
                        v.getMinisterio().getFoto(),
                        v.getPapel()))
                .toList();
    }

    /** Ministérios onde o usuário é líder (todos para pastor). */
    @Transactional(readOnly = true)
    public List<MinisterioDoUsuarioDTO> listarMinisteriosLiderados(Usuario usuario) {
        if (isAcessoAmpliado(usuario)) {
            return listarMeusMinisterios(usuario);
        }
        Long membroId = membroDoUsuario(usuario).map(Membro::getId).orElse(null);
        if (membroId == null) return List.of();
        return ministerioMembroRepository.findByMembroId(membroId).stream()
                .filter(v -> v.getPapel() == PapelMinisterio.LIDER)
                .map(v -> new MinisterioDoUsuarioDTO(
                        v.getMinisterio().getId(),
                        v.getMinisterio().getNome(),
                        v.getMinisterio().getDescricao(),
                        v.getMinisterio().getFoto(),
                        v.getPapel()))
                .toList();
    }

    // ===== GESTÃO DE MEMBROS (líder do ministério) =====

    @Transactional(readOnly = true)
    public List<MembroMinisterioDTO> listarMembrosDoMinisterio(Long ministerioId, Usuario usuario) {
        validarLider(usuario, ministerioId);
        return ministerioMembroRepository.findByMinisterioId(ministerioId).stream()
                .map(v -> new MembroMinisterioDTO(
                        v.getId(),
                        v.getMembro().getId(),
                        v.getMembro().getNome(),
                        v.getMembro().getDocumento(),
                        v.getMembro().getTelefone(),
                        v.getMembro().getFoto(),
                        v.getPapel()))
                .toList();
    }

    /**
     * Lista membros ainda não vinculados ao ministério.
     *
     * <p>Não é {@code readOnly}: antes de listar, reconcilia pastores antigos que ainda
     * não têm registro em {@code membros}. Sem escrita habilitada o Postgres rejeita o
     * insert com "cannot execute INSERT in a read-only transaction".
     */
    @Transactional
    public List<MembroDisponivelDTO> listarMembrosDisponiveis(Long ministerioId, Usuario usuario) {
        validarLider(usuario, ministerioId);
        if (!ministerioRepository.existsById(ministerioId)) {
            throw new ResourceNotFoundException("Ministério", ministerioId);
        }

        // Pastores cadastrados antes da criação automática de membros não têm registro
        // em `membros` e por isso não apareceriam na lista. A reconciliação é idempotente.
        usuarioService.reconciliarMembrosDosCargos();

        Set<Long> jaVinculados = ministerioMembroRepository.findByMinisterioId(ministerioId).stream()
                .map(v -> v.getMembro().getId())
                .collect(Collectors.toSet());

        return membroRepository.findAll().stream()
                .filter(m -> !jaVinculados.contains(m.getId()))
                .sorted(Comparator.comparing(Membro::getNome, String.CASE_INSENSITIVE_ORDER))
                .map(m -> new MembroDisponivelDTO(m.getId(), m.getNome(), m.getDocumento(), m.getTelefone()))
                .toList();
    }

    @Transactional
    public void adicionarMembro(Long ministerioId, AdicionarMembroRequestDTO dto, Usuario usuario) {
        validarLider(usuario, ministerioId);

        Membro membro = membroRepository.findById(dto.membroId())
                .orElseThrow(() -> new ResourceNotFoundException("Membro", dto.membroId()));

        var ministerio = ministerioRepository.findById(ministerioId)
                .orElseThrow(() -> new ResourceNotFoundException("Ministério", ministerioId));

        // Se o membro não tem Usuário vinculado, cria automaticamente
        if (membro.getDocumento() != null && !membro.getDocumento().isEmpty()) {
            Optional<Usuario> usuarioExistente = usuarioRepository.findByDocumento(membro.getDocumento());
            if (usuarioExistente.isEmpty()) {
                // Gera email a partir do documento
                String email = membro.getDocumento().replaceAll("[^a-zA-Z0-9]", "") + "@icert.local";
                
                // Verifica se o email já está em uso
                if (usuarioRepository.existsByEmail(email)) {
                    // Adiciona sufixo numérico para evitar conflito
                    int counter = 1;
                    while (usuarioRepository.existsByEmail(membro.getDocumento().replaceAll("[^a-zA-Z0-9]", "") + counter + "@icert.local")) {
                        counter++;
                    }
                    email = membro.getDocumento().replaceAll("[^a-zA-Z0-9]", "") + counter + "@icert.local";
                }

                Usuario novoUsuario = Usuario.builder()
                        .nome(membro.getNome())
                        .documento(membro.getDocumento())
                        .email(email)
                        .senha(passwordEncoder.encode(SENHA_TEMPORARIA))
                        .nivel(NivelAcesso.MEMBRO)
                        .senhaTemporaria(true)
                        .idPessoa(membro.getId())
                        .build();
                
                usuarioRepository.save(novoUsuario);
            } else {
                // Se já existe Usuário, garante que o idPessoa está vinculado.
                // Só para nível MEMBRO: nos cargos (pastor, tesoureiro, secretário) o
                // idPessoa aponta para a tabela do cargo e não pode ser sobrescrito.
                Usuario usuarioEncontrado = usuarioExistente.get();
                if (usuarioEncontrado.getNivel() == NivelAcesso.MEMBRO
                        && (usuarioEncontrado.getIdPessoa() == null
                            || !usuarioEncontrado.getIdPessoa().equals(membro.getId()))) {
                    usuarioEncontrado.setIdPessoa(membro.getId());
                    usuarioRepository.save(usuarioEncontrado);
                }
            }
        }

        // Upsert: se o vínculo já existe, apenas atualiza o papel
        MinisterioMembro vinculo = ministerioMembroRepository
                .findByMinisterioIdAndMembroId(ministerioId, dto.membroId())
                .orElse(MinisterioMembro.builder()
                        .ministerio(ministerio)
                        .membro(membro)
                        .build());
        vinculo.setPapel(dto.papel());
        ministerioMembroRepository.save(vinculo);
    }

    @Transactional
    public void alterarPapel(Long ministerioId, Long membroId, PapelMinisterio papel, Usuario usuario) {
        validarLider(usuario, ministerioId);
        var vinculo = ministerioMembroRepository.findByMinisterioIdAndMembroId(ministerioId, membroId)
                .orElseThrow(() -> new BusinessException("Membro não pertence a este ministério"));
        vinculo.setPapel(papel);
        ministerioMembroRepository.save(vinculo);
    }

    @Transactional
    public void removerMembro(Long ministerioId, Long membroId, Usuario usuario) {
        validarLider(usuario, ministerioId);
        ministerioMembroRepository.findByMinisterioIdAndMembroId(ministerioId, membroId)
                .ifPresent(ministerioMembroRepository::delete);
    }

    // ===== ESCALAS =====

    /** Escalas dos ministérios do usuário (todas para pastor). */
//    @Transactional(readOnly = true)
//    public List<EscalaResponseDTO> listarMinhasEscalas(Usuario usuario) {
//        if (isAcessoAmpliado(usuario)) {
//            return escalaService.listar();
//        }
//        Long membroId = membroDoUsuario(usuario).map(Membro::getId).orElse(null);
//        if (membroId == null) return List.of();
//        var ministerioIds = ministerioMembroRepository.findByMembroId(membroId).stream()
//                .map(v -> v.getMinisterio().getId())
//                .toList();
//        if (ministerioIds.isEmpty()) return List.of();
//        return escalaRepository.findByMinisterioIdIn(ministerioIds).stream()
//                .map(e -> EscalaResponseDTO.fromEntity(e, e.getDatas().size(), e.getConfirmacoes().size()))
//                .toList();
//    }

    @Transactional(readOnly = true)
    public List<EscalaResponseDTO> listarMinhasEscalas(Usuario usuario) {
        List<Escala> escalas;

        if (isAcessoAmpliado(usuario)) {
            // Pastores/líderes administrativos veem TODAS as escalas
            escalas = escalaRepository.findAll();
        } else {
            // Membros padrão: buscar escalas dos ministérios e filtrar por status
            Long membroId = membroDoUsuario(usuario).map(Membro::getId).orElse(null);
            if (membroId == null) return List.of();
            var ministerioIds = ministerioMembroRepository.findByMembroId(membroId).stream()
                    .map(v -> v.getMinisterio().getId())
                    .toList();
            if (ministerioIds.isEmpty()) return List.of();
            escalas = escalaRepository.findByMinisterioIdIn(ministerioIds);
            
            // Filtrar: apenas escalas abertas para membros padrão (não líderes)
            escalas = escalas.stream()
                    .filter(e -> e.isAberta() || isLiderDoMinisterio(usuario, e.getMinisterioId()))
                    .toList();
        }

        // Busca em lote os nomes dos ministérios envolvidos
        var idsMinisterios = escalas.stream()
                .map(Escala::getMinisterioId)
                .filter(java.util.Objects::nonNull)
                .distinct()
                .toList();

        Map<Long, String> nomesPorMinisterio = ministerioRepository.findAllById(idsMinisterios).stream()
                .collect(Collectors.toMap(m -> m.getId(), m -> m.getNome()));

        return escalas.stream()
                .sorted(java.util.Comparator.comparing(Escala::getCreatedAt).reversed())
                .map(e -> EscalaResponseDTO.fromEntity(
                        e,
                        e.getDatas().size(),
                        e.getConfirmacoes().size(),
                        nomesPorMinisterio.get(e.getMinisterioId())
                ))
                .toList();
    }


    /** Escalas de um ministério específico (membro do ministério ou pastor). */
    @Transactional(readOnly = true)
    public List<EscalaResponseDTO> listarEscalasDoMinisterio(Long ministerioId, Usuario usuario) {
        validarMembro(usuario, ministerioId);
        
        List<Escala> escalas = escalaRepository.findByMinisterioId(ministerioId);
        
        // Se não é líder do ministério, mostrar apenas escalas abertas
        if (!isLiderDoMinisterio(usuario, ministerioId)) {
            escalas = escalas.stream()
                    .filter(Escala::isAberta)
                    .toList();
        }
        
        return escalas.stream()
                .map(e -> EscalaResponseDTO.fromEntity(e, e.getDatas().size(), e.getConfirmacoes().size()))
                .toList();
    }

    /** Detalhe de uma escala (requer vínculo com o ministério ou pastor). */
    @Transactional(readOnly = true)
    public EscalaDetalhadaResponseDTO buscarEscala(Long escalaId, Usuario usuario) {
        Escala escala = escalaRepository.findById(escalaId)
                .orElseThrow(() -> new ResourceNotFoundException("Escala", escalaId));
        validarMembro(usuario, escala.getMinisterioId());
        return escalaService.buscarPorId(escalaId);
    }

    /** Cria escala vinculada a um ministério (apenas líder/pastor). */
    @Transactional
    public EscalaResponseDTO criarEscala(Long ministerioId, String titulo, Usuario usuario) {
        validarLider(usuario, ministerioId);
        return escalaService.criar(new EscalaRequestDTO(titulo, ministerioId));
    }

    // ===== MONTAGEM DA ESCALA (líder do ministério) =====

    /** Adiciona data à escala (líder do ministério/pastor). */
    @Transactional
    public EscalaDataDTO adicionarData(Long escalaId, EscalaDataDTO dto, Usuario usuario) {
        validarLiderDaEscala(usuario, escalaId);
        return escalaService.adicionarData(escalaId, dto);
    }

    /**
     * Cultos fixos ativos disponíveis para o líder montar a escala.
     * Pastores veem todos; demais precisam ser líder de algum ministério.
     */
    @Transactional(readOnly = true)
    public List<com.sg.config.dto.CultoFixoResponseDTO> listarCultosFixosAtivos(Usuario usuario) {
        if (!isAcessoAmpliado(usuario)) {
            Long membroId = membroDoUsuario(usuario).map(Membro::getId).orElse(null);
            if (membroId == null) {
                throw new BusinessException("Acesso negado: usuário não é membro da igreja");
            }
            boolean ehLider = ministerioMembroRepository.findAll().stream()
                    .anyMatch(mm -> mm.getMembro() != null
                            && membroId.equals(mm.getMembro().getId())
                            && mm.getPapel() == PapelMinisterio.LIDER);
            if (!ehLider) {
                throw new BusinessException("Acesso negado: apenas líderes de ministério podem gerar datas");
            }
        }

        return cultoFixoRepository.findByAtivoTrueOrderByDiaSemanaAscHorarioAsc().stream()
                .map(com.sg.config.dto.CultoFixoResponseDTO::fromEntity)
                .toList();
    }

    /**
     * Prévia da geração automática de datas a partir dos cultos fixos da igreja.
     * Não grava nada: apenas devolve as datas calculadas e quais já existem.
     */
    @Transactional(readOnly = true)
    public PreviaDatasResponseDTO previaDatas(Long escalaId, GerarDatasRequestDTO dto, Usuario usuario) {
        validarLiderDaEscala(usuario, escalaId);
        return calcularDatas(escalaId, dto, false);
    }

    /**
     * Gera as datas na escala a partir dos cultos fixos, ignorando as que já existem.
     */
    @Transactional
    public PreviaDatasResponseDTO gerarDatas(Long escalaId, GerarDatasRequestDTO dto, Usuario usuario) {
        validarLiderDaEscala(usuario, escalaId);
        return calcularDatas(escalaId, dto, true);
    }

    private PreviaDatasResponseDTO calcularDatas(Long escalaId, GerarDatasRequestDTO dto, boolean persistir) {
        Escala escala = escalaRepository.findById(escalaId)
                .orElseThrow(() -> new ResourceNotFoundException("Escala", escalaId));

        if (!escala.isAberta()) {
            throw new BusinessException("Escala fechada não pode receber novas datas. Reabra a escala primeiro.");
        }
        if (dto.inicio().isAfter(dto.fim())) {
            throw new BusinessException("A data inicial não pode ser posterior à data final.");
        }
        if (dto.fim().isAfter(dto.inicio().plusMonths(12))) {
            throw new BusinessException("O intervalo máximo para geração é de 12 meses.");
        }

        List<CultoFixo> cultos = cultoFixoRepository.findAllById(dto.cultoFixoIds());
        if (cultos.isEmpty()) {
            throw new BusinessException("Selecione ao menos um culto fixo ativo.");
        }
        for (CultoFixo culto : cultos) {
            if (!Boolean.TRUE.equals(culto.getAtivo())) {
                throw new BusinessException("O culto '" + culto.getNome() + "' está desativado.");
            }
        }

        Set<String> existentes = escalaDataRepository.findByEscalaIdOrderByDataAscHorarioAsc(escalaId).stream()
                .map(d -> d.getData() + "|" + d.getHorario())
                .collect(Collectors.toSet());

        List<PreviaDatasResponseDTO.DataGeradaDTO> geradas = new ArrayList<>();
        int novas = 0;
        int repetidas = 0;

        for (CultoFixo culto : cultos) {
            LocalDate data = dto.inicio();
            while (!data.isAfter(dto.fim())) {
                if (DiaSemana.fromDayOfWeek(data.getDayOfWeek()) == culto.getDiaSemana()) {
                    boolean jaExiste = existentes.contains(data + "|" + culto.getHorario());
                    if (jaExiste) {
                        repetidas++;
                    } else {
                        novas++;
                        if (persistir) {
                            escalaDataRepository.save(EscalaData.builder()
                                    .escala(escala)
                                    .nomeEvento(culto.getNome())
                                    .data(data)
                                    .horario(culto.getHorario())
                                    .local(culto.getLocal())
                                    .build());
                            existentes.add(data + "|" + culto.getHorario());
                        }
                    }
                    geradas.add(new PreviaDatasResponseDTO.DataGeradaDTO(
                            culto.getId(), culto.getNome(), data, culto.getDiaSemana(),
                            culto.getHorario(), culto.getLocal(), jaExiste));
                }
                data = data.plusDays(1);
            }
        }

        geradas.sort(Comparator.comparing(PreviaDatasResponseDTO.DataGeradaDTO::data)
                .thenComparing(PreviaDatasResponseDTO.DataGeradaDTO::horario));

        return new PreviaDatasResponseDTO(geradas, geradas.size(), novas, repetidas);
    }

    /** Remove data da escala (líder do ministério/pastor). */
    @Transactional
    public void removerData(Long escalaId, Long dataId, Usuario usuario) {
        validarLiderDaEscala(usuario, escalaId);
        escalaService.removerData(escalaId, dataId);
    }

    /** Salva designações (montagem) de uma data (líder do ministério/pastor). */
    @Transactional
    public void salvarDesignacoes(Long escalaId, Long dataId, List<EscalaDesignacaoRequestDTO> designacoes, Usuario usuario) {
        validarLiderDaEscala(usuario, escalaId);
        escalaService.salvarDesignacoes(escalaId, dataId, designacoes);
    }

    /** Salva músicas (repertório) de uma data (líder do ministério/pastor). */
    @Transactional
    public void salvarMusicas(Long escalaId, Long dataId, List<EscalaMusicaDTO> musicas, Usuario usuario) {
        validarLiderDaEscala(usuario, escalaId);
        escalaService.salvarMusicas(escalaId, dataId, musicas);
    }

    // ===== REPERTÓRIO DO MINISTRO DESIGNADO =====

    /**
     * Datas em que o usuário logado é o ministro designado.
     * Independe de a escala estar aberta: o ministro do dia sempre vê o próprio repertório.
     */
    @Transactional(readOnly = true)
    public List<RepertorioResumoDTO> listarRepertorios(Usuario usuario) {
        if (isAcessoAmpliado(usuario)) {
            return escalaDataRepository.findAll().stream()
                    .sorted(Comparator.comparing(EscalaData::getData).thenComparing(EscalaData::getHorario))
                    .map(this::toRepertorioResumo)
                    .toList();
        }

        Long membroId = membroDoUsuario(usuario).map(Membro::getId).orElse(null);
        if (membroId == null) return List.of();

        return designacaoRepository
                .findByConfirmacaoMembroIdAndInstrumento(membroId, INSTRUMENTO_MINISTRO).stream()
                .map(com.sg.escala.EscalaDesignacao::getEscalaData)
                .filter(java.util.Objects::nonNull)
                .distinct()
                .sorted(Comparator.comparing(EscalaData::getData).thenComparing(EscalaData::getHorario))
                .map(this::toRepertorioResumo)
                .toList();
    }

    /** Detalhe do repertório de uma data, restrito ao ministro designado (ou pastor). */
    @Transactional(readOnly = true)
    public RepertorioDetalheDTO buscarRepertorio(Long dataId, Usuario usuario) {
        EscalaData data = validarMinistroDaData(usuario, dataId);
        return new RepertorioDetalheDTO(
                toRepertorioResumo(data),
                escalaService.listarMusicas(dataId));
    }

    /** Salva o repertório de uma data, restrito ao ministro designado (ou pastor). */
    @Transactional
    public void salvarMusicasRepertorio(Long dataId, List<EscalaMusicaDTO> musicas, Usuario usuario) {
        EscalaData data = validarMinistroDaData(usuario, dataId);
        escalaService.salvarMusicas(data.getEscala().getId(), dataId, musicas);
    }

    /**
     * Autoriza a alteração do repertório de uma data.
     * Camada 1: exige designação com instrumento "Ministro" para o membro logado naquela data.
     * Camada 2: exige vínculo com o ministério ao qual a escala pertence.
     */
    private EscalaData validarMinistroDaData(Usuario usuario, Long dataId) {
        EscalaData data = escalaDataRepository.findById(dataId)
                .orElseThrow(() -> new ResourceNotFoundException("Data da escala", dataId));

        if (isAcessoAmpliado(usuario)) return data;

        Long membroId = membroDoUsuario(usuario).map(Membro::getId).orElse(null);
        if (membroId == null) {
            throw new BusinessException("Acesso negado: usuário não é membro da igreja");
        }

        boolean ehMinistroDaData = designacaoRepository
                .findByConfirmacaoMembroIdAndInstrumento(membroId, INSTRUMENTO_MINISTRO).stream()
                .anyMatch(d -> d.getEscalaData() != null && dataId.equals(d.getEscalaData().getId()));
        if (!ehMinistroDaData) {
            throw new BusinessException(
                    "Acesso negado: apenas o ministro designado para esta data pode alterar o repertório");
        }

        Long ministerioId = data.getEscala() != null ? data.getEscala().getMinisterioId() : null;
        if (ministerioId != null
                && !ministerioMembroRepository.existsByMinisterioIdAndMembroId(ministerioId, membroId)) {
            throw new BusinessException("Acesso negado: usuário não participa do ministério desta escala");
        }

        return data;
    }

    private RepertorioResumoDTO toRepertorioResumo(EscalaData data) {
        Escala escala = data.getEscala();
        String ministerioNome = escala != null && escala.getMinisterioId() != null
                ? ministerioRepository.findById(escala.getMinisterioId())
                        .map(com.sg.ministerios.Ministerio::getNome).orElse(null)
                : null;
        return new RepertorioResumoDTO(
                data.getId(),
                escala != null ? escala.getId() : null,
                escala != null ? escala.getTitulo() : null,
                ministerioNome,
                data.getNomeEvento(),
                data.getData(),
                data.getHorario(),
                data.getLocal(),
                escala != null && escala.isAberta(),
                escalaService.listarMusicas(data.getId()).size());
    }

    /** Abre/fecha a escala para confirmações (líder do ministério/pastor). */
    @Transactional
    public void toggleEscala(Long escalaId, Usuario usuario) {
        validarLiderDaEscala(usuario, escalaId);
        escalaService.toggleEscala(escalaId);
    }

    /** Gera/obtém o link público do resultado (líder do ministério/pastor). */
    @Transactional
    public String gerarLinkResultado(Long escalaId, Usuario usuario) {
        validarLiderDaEscala(usuario, escalaId);
        return escalaService.gerarLinkResultado(escalaId);
    }

    /** Atualiza o título de uma escala (líder do ministério/pastor). */
    @Transactional
    public EscalaResponseDTO atualizarEscala(Long escalaId, String novoTitulo, Usuario usuario) {
        validarLiderDaEscala(usuario, escalaId);
        Escala escala = escalaRepository.findById(escalaId)
                .orElseThrow(() -> new ResourceNotFoundException("Escala", escalaId));
        escala.setTitulo(novoTitulo);
        escalaRepository.save(escala);
        return EscalaResponseDTO.fromEntity(
                escala,
                escala.getDatas().size(),
                escala.getConfirmacoes().size()
        );
    }

    /** Deleta uma escala (líder do ministério/pastor). */
    @Transactional
    public void deletarEscala(Long escalaId, Usuario usuario) {
        validarLiderDaEscala(usuario, escalaId);
        escalaRepository.deleteById(escalaId);
    }

    // ===== CONFIRMAÇÃO LOGADA (sem token) =====

    /** Confirma ou atualiza a disponibilidade do membro logado para as datas escolhidas. */
    @Transactional
    public EscalaConfirmacaoResponseDTO confirmarDisponibilidade(Long escalaId, List<Long> dataIds, Usuario usuario) {
        Escala escala = escalaRepository.findById(escalaId)
                .orElseThrow(() -> new ResourceNotFoundException("Escala", escalaId));
        validarMembro(usuario, escala.getMinisterioId());

        Membro membro = membroDoUsuario(usuario)
                .orElseThrow(() -> new BusinessException("Seu usuário não está vinculado a um membro da igreja"));

        EscalaConfirmacao confirmacao = confirmacaoRepository.findByEscalaIdAndMembroId(escalaId, membro.getId())
                .orElse(EscalaConfirmacao.builder()
                        .escala(escala)
                        .membro(membro)
                        .nome(membro.getNome())
                        .celular(membro.getTelefone())
                        .build());

        var datas = escalaDataRepository.findAllById(dataIds);
        // Garante que todas as datas confirmadas pertencem a esta escala
        if (datas.size() != dataIds.size()
                || datas.stream().anyMatch(d -> !d.getEscala().getId().equals(escala.getId()))) {
            throw new BusinessException("Uma ou mais datas não pertencem a esta escala");
        }
        // Bloqueia a mesma data + horário em outro ministério
        escalaConflitoService.validar(membro.getId(), escala, datas);
        confirmacao.setDatas(datas);
        confirmacao = confirmacaoRepository.save(confirmacao);

        return EscalaConfirmacaoResponseDTO.fromEntity(confirmacao, dataIds);
    }

    /**
     * Datas da escala que o membro logado já confirmou em outro ministério no mesmo
     * dia e horário. Usado pela tela para desabilitar essas datas antes do clique.
     */
    @Transactional(readOnly = true)
    public List<EscalaConflitoDTO> conflitosDaEscala(Long escalaId, Usuario usuario) {
        Escala escala = escalaRepository.findById(escalaId)
                .orElseThrow(() -> new ResourceNotFoundException("Escala", escalaId));
        validarMembro(usuario, escala.getMinisterioId());

        Optional<Membro> membro = membroDoUsuario(usuario);
        if (membro.isEmpty()) {
            return List.of();
        }
        var datas = escalaDataRepository.findByEscalaIdOrderByDataAscHorarioAsc(escalaId);
        return escalaConflitoService.conflitos(membro.get().getId(), escala, datas);
    }

    /** Cancela a confirmação do membro logado em uma escala. */
    @Transactional
    public void cancelarConfirmacao(Long escalaId, Usuario usuario) {
        Membro membro = membroDoUsuario(usuario)
                .orElseThrow(() -> new BusinessException("Seu usuário não está vinculado a um membro da igreja"));
        confirmacaoRepository.findByEscalaIdAndMembroId(escalaId, membro.getId())
                .ifPresent(confirmacaoRepository::delete);
    }

    // ===== HELPERS / PERMISSÕES =====

    /** Pastores têm acesso ampliado a todos os ministérios. */
    private boolean isAcessoAmpliado(Usuario usuario) {
        return usuario.getNivel() == NivelAcesso.PASTOR_PRESIDENTE
                || usuario.getNivel() == NivelAcesso.PASTOR_AUXILIAR;
    }

    /**
     * Membro da igreja vinculado ao usuário, independente do nível de acesso.
     * Um pastor/tesoureiro/secretário que também serve em um ministério mantém seus vínculos
     * (papéis compostos) e pode confirmar disponibilidade normalmente.
     *
     * <p>O {@code idPessoa} é polimórfico: aponta para {@code membros} quando o nível é
     * {@code MEMBRO} e para a tabela do cargo (bispos, presbíteros, tesoureiros, secretários)
     * nos demais níveis. Por isso ele só é usado como atalho para {@code MEMBRO}; os outros
     * níveis são resolvidos pelo documento, que é a chave canônica do vínculo.
     */
    private Optional<Membro> membroDoUsuario(Usuario usuario) {
        if (usuario.getNivel() == NivelAcesso.MEMBRO && usuario.getIdPessoa() != null) {
            Optional<Membro> porIdPessoa = membroRepository.findById(usuario.getIdPessoa());
            if (porIdPessoa.isPresent()) {
                return porIdPessoa;
            }
        }
        String documento = usuario.getDocumento();
        if (documento != null && !documento.isBlank()) {
            return membroRepository.findByDocumentoIgnoreCase(documento.trim()).stream().findFirst();
        }
        // Cargo reconciliado sem documento: o vínculo cai para o nome, restrito a
        // membros sem documento para não confundir homônimos cadastrados.
        String nome = usuario.getNome() == null ? "" : usuario.getNome().trim();
        if (nome.isEmpty()) {
            return Optional.empty();
        }
        return membroRepository.findAll().stream()
                .filter(m -> m.getDocumento() == null || m.getDocumento().isBlank())
                .filter(m -> m.getNome() != null && m.getNome().trim().equalsIgnoreCase(nome))
                .findFirst();
    }

    /**
     * Mapa ministerioId → papel do usuário logado (vazio se o usuário não possui idPessoa).
     * Usado para exibir o papel real do pastor nos ministérios onde ele também serve.
     */
    private Map<Long, PapelMinisterio> papeisDoUsuario(Usuario usuario) {
        Long membroId = membroDoUsuario(usuario).map(Membro::getId).orElse(null);
        if (membroId == null) return Map.of();
        return ministerioMembroRepository.findByMembroId(membroId).stream()
                .collect(Collectors.toMap(v -> v.getMinisterio().getId(), MinisterioMembro::getPapel));
    }

    /**
     * Verifica se o usuário é líder do ministério específico.
     * Pastores são considerados líderes de todos os ministérios.
     */
    private boolean isLiderDoMinisterio(Usuario usuario, Long ministerioId) {
        if (ministerioId == null) return false;
        if (isAcessoAmpliado(usuario)) return true;  // Pastores são líderes em tudo
        
        Long membroId = membroDoUsuario(usuario).map(Membro::getId).orElse(null);
        if (membroId == null) return false;
        
        return ministerioMembroRepository.existsByMinisterioIdAndMembroIdAndPapel(
                ministerioId, membroId, PapelMinisterio.LIDER);
    }

    /** Lança exceção se o usuário não for líder do ministério (nem pastor). */
    private void validarLider(Usuario usuario, Long ministerioId) {
        if (isAcessoAmpliado(usuario)) return;
        Long membroId = membroDoUsuario(usuario).map(Membro::getId).orElse(null);
        if (membroId == null
                || !ministerioMembroRepository.existsByMinisterioIdAndMembroIdAndPapel(
                        ministerioId, membroId, PapelMinisterio.LIDER)) {
            throw new BusinessException("Acesso negado: apenas o líder deste ministério pode realizar esta ação");
        }
    }

    /** Valida liderança sobre a escala (pelo ministério ao qual ela pertence). */
    private void validarLiderDaEscala(Usuario usuario, Long escalaId) {
        Escala escala = escalaRepository.findById(escalaId)
                .orElseThrow(() -> new ResourceNotFoundException("Escala", escalaId));
        if (escala.getMinisterioId() == null) {
            // Escala genérica: apenas pastores podem montar
            if (!isAcessoAmpliado(usuario)) {
                throw new BusinessException("Acesso negado: esta escala não pertence a um ministério");
            }
            return;
        }
        validarLider(usuario, escala.getMinisterioId());
    }

    /** Lança exceção se o usuário não for membro do ministério (nem pastor). */
    private void validarMembro(Usuario usuario, Long ministerioId) {
        if (isAcessoAmpliado(usuario)) return;
        Long membroId = membroDoUsuario(usuario).map(Membro::getId).orElse(null);
        if (membroId == null) {
            throw new BusinessException("Acesso negado: usuário não é membro da igreja");
        }
        if (ministerioId != null && !ministerioMembroRepository.existsByMinisterioIdAndMembroId(ministerioId, membroId)) {
            throw new BusinessException("Acesso negado: você não participa deste ministério");
        }
    }
}
