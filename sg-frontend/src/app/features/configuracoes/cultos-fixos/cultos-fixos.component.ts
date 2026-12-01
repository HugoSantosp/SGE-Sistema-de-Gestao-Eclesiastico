import { Component, OnInit } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Router } from '@angular/router';
import { ToastService } from '../../../shared/services/toast.service';

interface CultoFixo {
  id: number;
  nome: string;
  diaSemana: string;
  horario: string;
  local: string;
  ativo: boolean;
}

@Component({
  selector: 'app-cultos-fixos',
  templateUrl: './cultos-fixos.component.html',
  styles: [':host { display: contents; }']
})
export class CultosFixosComponent implements OnInit {
  cultos: CultoFixo[] = [];
  loading = true;
  salvando = false;
  erro = '';

  editandoId: number | null = null;
  form = { nome: '', diaSemana: 'QUARTA', horario: '19:30', local: '' };

  readonly dias = [
    { valor: 'SEGUNDA', label: 'Segunda-feira' },
    { valor: 'TERCA', label: 'Terça-feira' },
    { valor: 'QUARTA', label: 'Quarta-feira' },
    { valor: 'QUINTA', label: 'Quinta-feira' },
    { valor: 'SEXTA', label: 'Sexta-feira' },
    { valor: 'SABADO', label: 'Sábado' },
    { valor: 'DOMINGO', label: 'Domingo' }
  ];

  constructor(
    private http: HttpClient,
    private router: Router,
    private toast: ToastService
  ) {}

  ngOnInit(): void {
    this.carregar();
  }

  carregar(): void {
    this.loading = true;
    this.erro = '';

    this.http.get<CultoFixo[]>('/api/config/cultos-fixos').subscribe({
      next: (lista) => {
        this.cultos = lista;
        this.loading = false;
      },
      error: (err) => {
        this.loading = false;
        this.erro = err?.error?.message || 'Não foi possível carregar os cultos fixos.';
      }
    });
  }

  salvar(): void {
    if (!this.form.nome.trim() || !this.form.horario || !this.form.local.trim()) {
      this.toast.error('Preencha nome, horário e local.');
      return;
    }

    this.salvando = true;
    const corpo = {
      nome: this.form.nome.trim(),
      diaSemana: this.form.diaSemana,
      horario: this.form.horario.length === 5 ? `${this.form.horario}:00` : this.form.horario,
      local: this.form.local.trim(),
      ativo: true
    };

    const requisicao = this.editandoId
      ? this.http.put(`/api/config/cultos-fixos/${this.editandoId}`, corpo)
      : this.http.post('/api/config/cultos-fixos', corpo);

    requisicao.subscribe({
      next: () => {
        this.salvando = false;
        this.toast.success(this.editandoId ? 'Culto fixo atualizado.' : 'Culto fixo cadastrado.');
        this.cancelarEdicao();
        this.carregar();
      },
      error: (err) => {
        this.salvando = false;
        this.toast.error(err?.error?.message || 'Erro ao salvar o culto fixo.');
      }
    });
  }

  editar(culto: CultoFixo): void {
    this.editandoId = culto.id;
    this.form = {
      nome: culto.nome,
      diaSemana: culto.diaSemana,
      horario: culto.horario?.substring(0, 5) || '19:30',
      local: culto.local
    };
  }

  cancelarEdicao(): void {
    this.editandoId = null;
    this.form = { nome: '', diaSemana: 'QUARTA', horario: '19:30', local: '' };
  }

  alternarAtivo(culto: CultoFixo): void {
    const acao = culto.ativo ? 'desativar' : 'ativar';
    this.http.patch(`/api/config/cultos-fixos/${culto.id}/${acao}`, {}).subscribe({
      next: () => {
        this.toast.success(culto.ativo ? 'Culto fixo desativado.' : 'Culto fixo ativado.');
        this.carregar();
      },
      error: (err) => this.toast.error(err?.error?.message || 'Erro ao alterar o culto fixo.')
    });
  }

  excluir(culto: CultoFixo): void {
    if (!confirm(`Excluir o culto fixo "${culto.nome}"?`)) return;

    this.http.delete(`/api/config/cultos-fixos/${culto.id}`).subscribe({
      next: () => {
        this.toast.success('Culto fixo excluído.');
        this.carregar();
      },
      error: (err) => this.toast.error(err?.error?.message || 'Erro ao excluir o culto fixo.')
    });
  }

  voltar(): void {
    this.router.navigate(['/configuracoes']);
  }

  rotuloDia(valor: string): string {
    return this.dias.find(d => d.valor === valor)?.label || valor;
  }

  hora(valor: string): string {
    return valor ? valor.substring(0, 5) : '';
  }
}
