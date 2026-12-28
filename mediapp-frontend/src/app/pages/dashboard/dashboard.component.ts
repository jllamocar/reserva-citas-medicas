import { Component, inject } from '@angular/core';
import { MatCardModule } from '@angular/material/card';
import { DashboardStore } from '../../store/dashboard.store';

// Pantalla de llegada despues del login: muestra el usuario autenticado (GET /auth/user)
@Component({
  selector: 'app-dashboard',
  imports: [MatCardModule],
  providers: [DashboardStore],
  template: `
    <section class="dashboard">
      <mat-card appearance="outlined">
        <mat-card-header>
          <mat-card-title><h1 class="title">Dashboard</h1></mat-card-title>
        </mat-card-header>
        <mat-card-content>
          @if (store.$username()) {
            <p>Bienvenido, <strong>{{ store.$username() }}</strong></p>
          } @else {
            <p>Cargando usuario...</p>
          }
        </mat-card-content>
      </mat-card>
    </section>
  `,
  styles: `
    .dashboard { padding: 16px; }
    .title { margin: 0; font-size: 1.5rem; }
  `,
})
export class DashboardComponent {
  protected readonly store = inject(DashboardStore);
}
