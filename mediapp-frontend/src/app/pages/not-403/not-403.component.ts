import { Component } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { RouterLink } from '@angular/router';

// Destino de certGuard cuando la URL no esta en el menu del usuario
@Component({
  selector: 'app-not-403',
  imports: [MatButtonModule, RouterLink],
  template: `
    <section class="not-403">
      <h1>403</h1>
      <p>No tiene permiso para ver esta página.</p>
      <a mat-flat-button routerLink="/pages/dashboard">Ir al dashboard</a>
    </section>
  `,
  styles: `
    .not-403 { padding: 16px; text-align: center; }
  `,
})
export class Not403Component {}
