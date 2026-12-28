import { Component, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatToolbarModule } from '@angular/material/toolbar';
import { DrugRagStore, MAX_TERM_LENGTH } from '../../store/drug-rag.store';

// Consulta de medicamentos sobre el libro de farmacologia (GET /v1/rag). Busqueda, no chat: el backend no guarda memoria
@Component({
  selector: 'app-drug-rag',
  host: { lang: 'es' },
  imports: [
    MatButtonModule,
    MatCardModule,
    MatFormFieldModule,
    MatIconModule,
    MatInputModule,
    MatProgressBarModule,
    MatToolbarModule
  ],
  // Store de pantalla: al salir se olvidan el termino y la respuesta
  providers: [DrugRagStore],
  styleUrl: './drug-rag.component.css',
  templateUrl: './drug-rag.component.html',
})
export class DrugRagComponent {

  protected readonly store = inject(DrugRagStore);

  protected readonly maxLength = MAX_TERM_LENGTH;

  // Medicamentos que si aparecen en farmacologia.pdf: el primer clic debe devolver una respuesta util
  protected readonly examples = ['Aspirina', 'Amoxicilina', 'Morfina', 'Digoxina'];

  // Una sola caja de texto: basta un signal, sin @angular/forms
  protected readonly $draft = signal('');

  onInput(event: Event) {
    this.$draft.set((event.target as HTMLInputElement).value);
  }

  isBlank() {
    return !this.$draft().trim();
  }

  search() {
    if (this.isBlank() || this.store.$loading()) {
      return;
    }
    this.store.search(this.$draft());
  }

  // Ejemplos e historial: llenan la caja y consultan
  pick(term: string) {
    if (this.store.$loading()) {
      return;
    }
    this.$draft.set(term);
    this.store.search(term);
  }

  clear() {
    this.store.clear();
    this.$draft.set('');
  }

}
