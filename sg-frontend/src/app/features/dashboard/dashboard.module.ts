import { NgModule } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterModule } from '@angular/router';
import { DashboardRoutingModule } from './dashboard-routing.module';
import { DashboardVisaoGeralComponent } from './visao-geral/dashboard-visao-geral.component';
import { DashboardPresidenteComponent } from './presidente/dashboard-presidente.component';
import { DashboardPastorComponent } from './pastor/dashboard-pastor.component';
import { DashboardTesoureiroComponent } from './tesoureiro/dashboard-tesoureiro.component';
import { DashboardSecretarioComponent } from './secretario/dashboard-secretario.component';

@NgModule({
  declarations: [
    DashboardVisaoGeralComponent,
    DashboardPresidenteComponent,
    DashboardPastorComponent,
    DashboardTesoureiroComponent,
    DashboardSecretarioComponent
  ],
  imports: [CommonModule, FormsModule, RouterModule, DashboardRoutingModule]
})
export class DashboardModule { }
