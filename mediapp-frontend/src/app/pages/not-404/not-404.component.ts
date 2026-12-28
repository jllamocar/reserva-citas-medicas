import { Component } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { RouterLink } from '@angular/router';

@Component({
  imports: [MatButtonModule, RouterLink],
  selector: 'app-not-404',
  template: `
    <section class="not-404">
      <h1>404 - Pagina no encontrada</h1>
      <p>No se encontró lo que estabas buscando.</p>
      <a mat-flat-button routerLink="/login">Ir al Login</a>
    </section>
  `,
  styles: `.not-403 { padding: 16px; }`,
})
export class Not404Component {}
