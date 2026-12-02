import { Component, OnInit } from '@angular/core';
import { Router } from '@angular/router';
import { MmApiService } from '../../core/services/mm-api.service';
import { MmAuthService } from '../../core/auth/mm-auth.service';
import { MinisterioDoUsuario, papelMinisterioLabel } from '../../core/models/mm.models';

@Component({
  selector: 'app-ministerios',
  templateUrl: './ministerios.component.html',
  styleUrls: ['./ministerios.component.scss']
})
export class MinisteriosComponent implements OnInit {
  ministerios: MinisterioDoUsuario[] = [];
  liderados: MinisterioDoUsuario[] = [];
  loading = true;
  error = '';
  userName = '';
  isPastor = false;
  /** Membro sem vínculo a nenhum ministério: não acessa nada além do aviso. */
  semVinculo = false;
  /** Datas em que o usuário logado é o ministro designado (0 esconde o atalho). */
  repertoriosCount = 0;
  /** Seção de repertórios aberta inline, sem trocar de rota. */
  mostrarRepertorios = false;

  /** Helper de template para rótulos de papel */
  papelLabel = papelMinisterioLabel;

  constructor(
    private api: MmApiService,
    private authService: MmAuthService,
    private router: Router
  ) {}

  ngOnInit(): void {
    this.userName = this.authService.getCurrentUser()?.nome?.split(' ')[0] || '';
    const nivel = this.authService.getCurrentUser()?.nivel || '';
    this.isPastor = nivel === 'PASTOR_PRESIDENTE' || nivel === 'PASTOR_AUXILIAR';
    this.carregar();
  }

  carregar(): void {
    this.loading = true;
    this.error = '';
    this.api.meusMinisterios().subscribe({
      next: (lista) => {
        this.ministerios = lista;
        // Pastores têm acesso ampliado: gerenciam qualquer ministério.
        // Membros só gerenciam onde possuem papel LIDER.
        this.liderados = this.isPastor ? lista : lista.filter(m => m.papel === 'LIDER');
        this.semVinculo = !this.isPastor && lista.length === 0;
        this.loading = false;
        this.carregarRepertorios();
      },
      error: () => {
        this.error = 'Erro ao carregar seus ministérios';
        this.loading = false;
      }
    });
  }

  /**
   * Conta as datas em que o usuário é o ministro designado.
   * Falha aqui não bloqueia a tela: o atalho apenas não aparece.
   */
  carregarRepertorios(): void {
    this.api.listarRepertorios().subscribe({
      next: (lista) => { this.repertoriosCount = lista.length; },
      error: () => { this.repertoriosCount = 0; }
    });
  }

  /** Abre a seção de repertórios na própria tela (sem navegar para outra rota). */
  abrirRepertorios(): void {
    this.mostrarRepertorios = true;
    setTimeout(() => window.scrollTo({ top: 0, behavior: 'smooth' }), 0);
  }

  fecharRepertorios(): void {
    this.mostrarRepertorios = false;
    setTimeout(() => window.scrollTo({ top: 0, behavior: 'smooth' }), 0);
  }

  abrirMinisterio(id: number): void {
    this.router.navigate(['/escalas'], { queryParams: { ministerio: id } });
  }

  gerenciarMinisterio(id: number): void {
    this.router.navigate(['/ministerios', id, 'gerenciar']);
  }

  sair(): void {
    this.authService.logout();
  }
}
