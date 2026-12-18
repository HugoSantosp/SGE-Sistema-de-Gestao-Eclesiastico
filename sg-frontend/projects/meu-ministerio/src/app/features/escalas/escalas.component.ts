import { Component, OnInit } from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';
import { MmApiService } from '../../core/services/mm-api.service';
import { MmAuthService } from '../../core/auth/mm-auth.service';
import { EscalaResponse, MinisterioDoUsuario } from '../../core/models/mm.models';

/** Escalas de um ministério, com os contadores usados no cabeçalho do grupo. */
export interface GrupoEscalas {
  ministerioId: number | null;
  nome: string;
  foto: string | null;
  abertas: number;
  fechadas: number;
  escalas: EscalaResponse[];
  /** Grupo começa recolhido; o usuário abre ao clicar no cabeçalho. */
  aberto: boolean;
}

@Component({
  selector: 'app-escalas',
  templateUrl: './escalas.component.html',
  styleUrls: ['./escalas.component.scss']
})
export class EscalasComponent implements OnInit {
  escalas: EscalaResponse[] = [];
  grupos: GrupoEscalas[] = [];
  loading = true;
  error = '';
  ministerioFiltro: number | null = null;

  /** id do ministério → foto (null quando não cadastrada). */
  private fotoPorMinisterio = new Map<number, string | null>();
  /** id do ministério → nome, para o fallback com a inicial. */
  private nomePorMinisterio = new Map<number, string>();

  constructor(
    private api: MmApiService,
    private authService: MmAuthService,
    private route: ActivatedRoute,
    private router: Router
  ) {}

  ngOnInit(): void {
    this.route.queryParams.subscribe(params => {
      this.ministerioFiltro = params['ministerio'] ? Number(params['ministerio']) : null;
      this.carregar();
    });
  }

  carregar(): void {
    this.loading = true;
    this.error = '';
    this.carregarMinisterios();
    this.api.minhasEscalas().subscribe({
      next: (lista) => {
        this.escalas = this.ministerioFiltro
          ? lista.filter(e => e.ministerioId === this.ministerioFiltro)
          : lista;
        this.agrupar();
        this.loading = false;
      },
      error: () => {
        this.error = 'Erro ao carregar as escalas';
        this.loading = false;
      }
    });
  }

  /**
   * Agrupa as escalas por ministério para o usuário abrir só o que interessa.
   * Todos os grupos começam recolhidos; quando a tela vem de um card de ministério
   * (`?ministerio=`), aquele grupo já abre expandido.
   */
  private agrupar(): void {
    const porMinisterio = new Map<number | null, GrupoEscalas>();

    this.escalas.forEach(e => {
      const chave = e.ministerioId ?? null;
      let grupo = porMinisterio.get(chave);
      if (!grupo) {
        grupo = {
          ministerioId: chave,
          nome: (chave != null ? this.nomePorMinisterio.get(chave) : null)
            || e.nomeMinisterio
            || 'Sem ministério',
          foto: chave != null ? (this.fotoPorMinisterio.get(chave) ?? null) : null,
          abertas: 0,
          fechadas: 0,
          escalas: [],
          aberto: false
        };
        porMinisterio.set(chave, grupo);
      }
      grupo.escalas.push(e);
      if (e.aberta) grupo.abertas++;
      else grupo.fechadas++;
    });

    this.grupos = Array.from(porMinisterio.values()).sort((a, b) => {
      // Grupos com escala aberta primeiro; depois alfabético
      if (a.abertas > 0 !== b.abertas > 0) return a.abertas > 0 ? -1 : 1;
      return a.nome.localeCompare(b.nome, 'pt-BR');
    });

    if (this.ministerioFiltro != null) {
      this.grupos.forEach(g => {
        if (g.ministerioId === this.ministerioFiltro) g.aberto = true;
      });
    }
  }

  alternarGrupo(grupo: GrupoEscalas): void {
    grupo.aberto = !grupo.aberto;
  }

  /** Inicial do ministério usada quando não há foto cadastrada. */
  inicialDoGrupo(grupo: GrupoEscalas): string {
    return (grupo.nome || '?').trim().charAt(0).toUpperCase();
  }

  /**
   * Carrega foto e nome dos ministérios do usuário para exibir no card.
   * Falha silenciosa: sem isso o card cai no fallback com a inicial.
   */
  private carregarMinisterios(): void {
    this.api.meusMinisterios().subscribe({
      next: (lista: MinisterioDoUsuario[]) => {
        this.fotoPorMinisterio.clear();
        this.nomePorMinisterio.clear();
        lista.forEach(m => {
          this.fotoPorMinisterio.set(m.id, m.foto);
          this.nomePorMinisterio.set(m.id, m.nome);
        });
        // Nome e foto chegam depois das escalas: reagrupa para o cabeçalho não ficar sem eles
        if (this.escalas.length > 0) this.agrupar();
      },
      error: () => {}
    });
  }

  abrirEscala(id: number): void {
    this.router.navigate(['/escalas', id]);
  }

  sair(): void {
    this.authService.logout();
  }

  formatarData(dataISO: string): string {
    if (!dataISO) return '';
    const [y, m, d] = dataISO.split('-');
    return `${d}/${m}/${y}`;
  }
}
