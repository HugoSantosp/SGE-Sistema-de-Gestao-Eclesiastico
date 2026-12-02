// ===== Auth =====

export interface LoginRequest {
  user: string;
  senha: string;
}

export interface LoginResponse {
  token: string;
  tipo: string;
  nome: string;
  nivel: string;
  id: number;
  senhaTemporaria: boolean;
}

export interface ApiMessageResponse {
  message: string;
}

export interface AlterarSenhaRequest {
  senhaAtual: string;
  novaSenha: string;
}

export interface PerfilResponse {
  id: number;
  nome: string;
  email: string;
  documento: string | null;
  nivel: string;
  foto: string | null;
}

export interface AtualizarPerfilRequest {
  nome: string;
  email: string;
  /** '' remove a foto; undefined mantém a atual. */
  foto?: string | null;
}

// ===== MeuMinisterio =====

/** Papéis que um membro pode ter dentro de um ministério (papéis compostos). */
export type PapelMinisterio =
  | 'LIDER'
  | 'INTEGRANTE'
  | 'MUSICO'
  | 'VOCALISTA'
  | 'BACKING_VOCAL'
  | 'TECNICO'
  | 'OPERADOR'
  | 'INTERCESSOR'
  | 'RECEPCAO'
  | 'FACILITADOR';

/** Rótulo amigável de cada papel (exibido em badges e selects). */
export const PAPEL_MINISTERIO_LABELS: Record<PapelMinisterio, string> = {
  LIDER: 'Líder',
  INTEGRANTE: 'Integrante',
  MUSICO: 'Músico',
  VOCALISTA: 'Vocalista',
  BACKING_VOCAL: 'Backing vocal',
  TECNICO: 'Técnico',
  OPERADOR: 'Operador',
  INTERCESSOR: 'Intercessor',
  RECEPCAO: 'Recepção',
  FACILITADOR: 'Facilitador'
};

/** Lista ordenada de papéis para preencher selects (Líder e Integrante primeiro). */
export const PAPEL_MINISTERIO_LIST: PapelMinisterio[] = [
  'LIDER', 'INTEGRANTE', 'MUSICO', 'VOCALISTA', 'BACKING_VOCAL',
  'TECNICO', 'OPERADOR', 'INTERCESSOR', 'RECEPCAO', 'FACILITADOR'
];

export function papelMinisterioLabel(papel: PapelMinisterio | null | undefined): string {
  return papel ? PAPEL_MINISTERIO_LABELS[papel] : '';
}

export interface MinisterioDoUsuario {
  id: number;
  nome: string;
  descricao: string | null;
  foto: string | null;
  papel: PapelMinisterio | null;
}

export interface MembroMinisterio {
  vinculoId: number;
  membroId: number;
  nome: string;
  documento: string | null;
  telefone: string | null;
  foto: string | null;
  papel: PapelMinisterio;
}

export interface EscalaResponse {
  id: number;
  titulo: string;
  ministerioId: number | null;
  nomeMinisterio: string | null;
  publicToken: string;
  resultadoToken: string | null;
  aberta: boolean;
  datasCount: number;
  confirmacoesCount: number;
  createdAt: string;
  updatedAt: string;
}

export interface DataDetalhada {
  id: number;
  nomeEvento: string;
  data: string;
  horario: string;
  local: string;
  designacoes: DesignacaoResponse[];
  musicas: MusicaDTO[];
}

export interface DesignacaoResponse {
  id: number;
  confirmacaoId: number;
  nomeIntegrante: string;
  instrumento: string;
  ordem: number;
  fotoIntegrante?: string;
}

export interface MusicaDTO {
  id?: number;
  nome: string;
  artista?: string;
  link?: string;
  tom?: string;
  observacao?: string;
  ordem?: number;
}

export interface ConfirmacaoResponse {
  id: number;
  membroId: number | null;
  membroNome: string | null;
  nome: string;
  email: string | null;
  celular: string | null;
  dataIds: number[];
  createdAt: string;
}

export interface EscalaDetalhada {
  id: number;
  titulo: string;
  ministerioId: number | null;
  publicToken: string;
  resultadoToken: string | null;
  aberta: boolean;
  datas: DataDetalhada[];
  confirmacoes: ConfirmacaoResponse[];
  createdAt: string;
  updatedAt: string;
}

export interface ConfirmarEscalaRequest {
  dataIds: number[];
}

/** Data já confirmada em outro ministério no mesmo dia e horário. */
export interface EscalaConflito {
  data: string;
  horario: string;
  nomeEvento: string;
  escalaId: number;
  escalaTitulo: string;
  ministerioId: number;
  ministerioNome: string;
}

export interface AdicionarMembroRequest {
  membroId: number;
  papel: PapelMinisterio;
}

export interface EscalaDataDTO {
  id?: number;
  nomeEvento: string;
  data: string;      // yyyy-MM-dd
  horario: string;   // HH:mm:ss
  local: string;
}

export interface DesignacaoRequest {
  confirmacaoId: number;
  instrumento: string;
  ordem?: number;
}

/** Culto recorrente cadastrado na igreja (SGE-Administração). */
export interface CultoFixo {
  id: number;
  igrejaId: number;
  nome: string;
  diaSemana: string;
  horario: string;
  local: string;
  ativo: boolean;
}

export interface GerarDatasRequest {
  cultoFixoIds: number[];
  inicio: string;
  fim: string;
}

export interface DataGerada {
  cultoFixoId: number;
  nomeEvento: string;
  data: string;
  diaSemana: string;
  horario: string;
  local: string;
  jaExiste: boolean;
}

export interface PreviaDatas {
  datas: DataGerada[];
  total: number;
  totalNovas: number;
  totalExistentes: number;
}

export interface MembroSimple {  id: number;
  nome: string;
  documento: string | null;
  telefone: string | null;
}

export interface MusicaSimple {
  id?: number;
  nome: string;
  artista?: string;
  link?: string;
  tom?: string;
  observacao?: string;
  ordem?: number;
}

/** Data em que o usuário logado é o ministro designado. */
export interface RepertorioResumo {
  dataId: number;
  escalaId: number | null;
  escalaTitulo: string | null;
  ministerioNome: string | null;
  nomeEvento: string;
  data: string;
  horario: string;
  local: string;
  escalaAberta: boolean;
  musicasCount: number;
}

export interface RepertorioDetalhe {
  resumo: RepertorioResumo;
  musicas: MusicaDTO[];
}
