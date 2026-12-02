import { Component, EventEmitter, OnInit, Output } from '@angular/core';
import { MmApiService } from '../../core/services/mm-api.service';
import { MusicaDTO, RepertorioResumo } from '../../core/models/mm.models';

@Component({
  selector: 'app-repertorios',
  templateUrl: './repertorios.component.html',
  styleUrls: ['./repertorios.component.scss']
})
export class RepertoriosComponent implements OnInit {
  /** Fecha a seção inline na tela principal do Meu Ministério. */
  @Output() voltar = new EventEmitter<void>();
  /** Avisa a tela principal para recalcular a contagem de repertórios. */
  @Output() atualizado = new EventEmitter<void>();

  repertorios: RepertorioResumo[] = [];
  loading = true;
  error = '';

  dataSelecionada: RepertorioResumo | null = null;
  musicas: MusicaDTO[] = [];
  carregandoDetalhe = false;
  salvando = false;
  erroDetalhe = '';
  sucesso = '';

  readonly tons = [
    'C', 'C#', 'D', 'D#', 'E', 'F', 'F#', 'G', 'G#', 'A', 'A#', 'B',
    'Cm', 'C#m', 'Dm', 'D#m', 'Em', 'Fm', 'F#m', 'Gm', 'G#m', 'Am', 'A#m', 'Bm'
  ];

  constructor(private api: MmApiService) {}

  ngOnInit(): void {
    this.carregar();
  }

  carregar(): void {
    this.loading = true;
    this.error = '';
    this.api.listarRepertorios().subscribe({
      next: (lista) => {
        this.repertorios = lista;
        this.loading = false;
      },
      error: () => {
        this.error = 'Não foi possível carregar seus repertórios.';
        this.loading = false;
      }
    });
  }

  abrir(item: RepertorioResumo): void {
    this.dataSelecionada = item;
    this.carregandoDetalhe = true;
    this.erroDetalhe = '';
    this.sucesso = '';
    this.musicas = [];
    this.api.buscarRepertorio(item.dataId).subscribe({
      next: (detalhe) => {
        this.musicas = detalhe.musicas.map(m => ({ ...m }));
        this.carregandoDetalhe = false;
      },
      error: () => {
        this.erroDetalhe = 'Não foi possível carregar o repertório desta data.';
        this.carregandoDetalhe = false;
      }
    });
  }

  fechar(): void {
    this.dataSelecionada = null;
    this.musicas = [];
    this.erroDetalhe = '';
    this.sucesso = '';
  }

  /** Fecha a seção inline (volta para a lista de ministérios). */
  fecharSecao(): void {
    this.voltar.emit();
  }

  adicionar(): void {
    this.musicas.push({ nome: '', artista: '', link: '', tom: '', observacao: '', ordem: this.musicas.length });
  }

  remover(i: number): void {
    this.musicas.splice(i, 1);
  }

  salvar(): void {
    if (!this.dataSelecionada) return;
    const invalida = this.musicas.some(m => !m.nome || !m.nome.trim());
    if (invalida) {
      this.erroDetalhe = 'Toda música precisa de um nome.';
      return;
    }
    this.salvando = true;
    this.erroDetalhe = '';
    this.sucesso = '';
    const payload: MusicaDTO[] = this.musicas.map((m, i) => ({
      nome: m.nome.trim(),
      artista: m.artista?.trim() || undefined,
      link: m.link?.trim() || undefined,
      tom: m.tom || undefined,
      observacao: m.observacao?.trim() || undefined,
      ordem: i
    }));
    this.api.salvarMusicasRepertorio(this.dataSelecionada.dataId, payload).subscribe({
      next: () => {
        this.salvando = false;
        this.sucesso = 'Repertório salvo com sucesso!';
        this.carregar();
        this.atualizado.emit();
      },
      error: (err) => {
        this.salvando = false;
        this.erroDetalhe = err?.error?.error || 'Não foi possível salvar o repertório.';
      }
    });
  }

  formatarData(data: string): string {
    if (!data) return '-';
    const [ano, mes, dia] = data.split('-');
    return `${dia}/${mes}/${ano}`;
  }

  diaSemana(data: string): string {
    if (!data) return '';
    const [ano, mes, dia] = data.split('-').map(Number);
    const nomes = ['Domingo', 'Segunda', 'Terça', 'Quarta', 'Quinta', 'Sexta', 'Sábado'];
    return nomes[new Date(ano, mes - 1, dia).getDay()];
  }

  horario(h: string): string {
    return h ? h.substring(0, 5) : '';
  }
}
