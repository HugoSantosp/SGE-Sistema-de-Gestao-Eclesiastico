import { Component, OnInit } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { ToastService } from '../../../shared/services/toast.service';

interface Indicadores {
  membrosAtivos: number | null;
  membrosInativos: number | null;
  tarefasPendentes: number | null;
  tarefasAtrasadas: number | null;
  eventosProximos: number | null;
  escalasAbertas: number | null;
  aniversariantesMes: number | null;
}

interface FinanceiroResumo {
  receitasRecebidas: number;
  despesasPagas: number;
  resultado: number;
  saldoDisponivel: number;
  contasPendentes: number;
  contasVencidas: number;
}

interface Alerta {
  tipo: string;
  titulo: string;
  detalhe: string;
  severidade: string;
  rota: string;
}

interface Compromisso {
  data: string;
  hora: string | null;
  titulo: string;
  tipo: string;
  local: string | null;
}

interface Atalho {
  label: string;
  icone: string;
  rota: string;
}

interface DashboardPrincipal {
  perfil: string;
  inicio: string;
  fim: string;
  indicadores: Indicadores;
  financeiro: FinanceiroResumo | null;
  alertas: Alerta[];
  agenda: Compromisso[];
  atalhos: Atalho[];
}

@Component({
  selector: 'app-dashboard-visao-geral',
  templateUrl: './dashboard-visao-geral.component.html',
  styles: [':host { display: contents; }']
})
export class DashboardVisaoGeralComponent implements OnInit {
  dados: DashboardPrincipal | null = null;
  loading = true;
  erro = '';
  periodo = 'MES_ATUAL';
  inicio = '';
  fim = '';

  constructor(private http: HttpClient, private toast: ToastService) {}

  ngOnInit(): void {
    this.aplicarPeriodo('MES_ATUAL');
  }

  aplicarPeriodo(preset: string): void {
    this.periodo = preset;
    const hoje = new Date();
    const ano = hoje.getFullYear();
    const mes = hoje.getMonth();

    const iso = (d: Date) => {
      const mm = String(d.getMonth() + 1).padStart(2, '0');
      const dd = String(d.getDate()).padStart(2, '0');
      return `${d.getFullYear()}-${mm}-${dd}`;
    };

    if (preset === 'MES_ANTERIOR') {
      this.inicio = iso(new Date(ano, mes - 1, 1));
      this.fim = iso(new Date(ano, mes, 0));
    } else {
      this.inicio = iso(new Date(ano, mes, 1));
      this.fim = iso(new Date(ano, mes + 1, 0));
    }

    this.carregar();
  }

  carregar(): void {
    this.loading = true;
    this.erro = '';

    const params = new HttpParams().set('inicio', this.inicio).set('fim', this.fim);
    this.http.get<DashboardPrincipal>('/api/dashboard', { params }).subscribe({
      next: (d) => {
        this.dados = d;
        this.loading = false;
      },
      error: (err) => {
        this.loading = false;
        this.dados = null;
        this.erro = err?.error?.message || 'Não foi possível carregar a visão geral.';
        this.toast.error(this.erro);
      }
    });
  }

  moeda(valor: any): string {
    return Number(valor ?? 0).toLocaleString('pt-BR', { style: 'currency', currency: 'BRL' });
  }

  corAlerta(severidade: string): string {
    switch (severidade) {
      case 'CRITICO': return '#ef4444';
      case 'ATENCAO': return '#f59e0b';
      default: return '#3b82f6';
    }
  }

  iconeAlerta(severidade: string): string {
    switch (severidade) {
      case 'CRITICO': return 'bi-exclamation-octagon';
      case 'ATENCAO': return 'bi-exclamation-triangle';
      default: return 'bi-info-circle';
    }
  }

  get temIndicadores(): boolean {
    const i = this.dados?.indicadores;
    if (!i) return false;
    return i.membrosAtivos !== null || i.tarefasPendentes !== null
      || i.eventosProximos !== null || i.escalasAbertas !== null;
  }
}
