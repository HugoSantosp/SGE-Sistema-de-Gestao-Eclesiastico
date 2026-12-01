import { NgModule } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterModule, Routes } from '@angular/router';
import { FormsModule } from '@angular/forms';
import { SharedModule } from '../../shared/shared.module';
import { GenericListComponent } from '../../shared/generic-list/generic-list.component';
import { GenericFormComponent } from '../../shared/generic-form/generic-form.component';
import { CultosFixosComponent } from './cultos-fixos/cultos-fixos.component';

const fields = [
  { name: 'nome', label: 'Nome', type: 'text', required: true },
  { name: 'valor', label: 'Valor', type: 'text', required: true },
  { name: 'qtdTarefa', label: 'Qtd. Tarefas', type: 'number' }
];

const routes: Routes = [
  { path: '', redirectTo: 'informacoes', pathMatch: 'full' },
  {
    path: 'informacoes',
    component: GenericListComponent,
    data: {
      title: 'Informações',
      api: '/api/config',
      icon: 'bi-gear',
      columns: ['nome', 'valor']
    }
  },
  {
    path: 'informacoes/novo',
    component: GenericFormComponent,
    data: { title: 'Informação', api: '/api/config', fields }
  },
  {
    path: 'informacoes/editar/:id',
    component: GenericFormComponent,
    data: { title: 'Informação', api: '/api/config', isEdit: true, fields }
  },
  {
    path: 'cultos-fixos',
    component: CultosFixosComponent
  }
];

@NgModule({
  declarations: [CultosFixosComponent],
  imports: [CommonModule, RouterModule.forChild(routes), FormsModule, SharedModule]
})
export class ConfiguracoesModule { }
