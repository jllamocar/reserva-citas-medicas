import { computed, inject, Service, signal } from '@angular/core';
import { finalize } from 'rxjs';
import { RagService } from '../services/rag.service';

// Largo maximo del termino: mantiene el mensaje compuesto lejos de cualquier limite de URI
export const MAX_TERM_LENGTH = 80;

// Ultimos terminos distintos consultados en esta visita
const MAX_HISTORY = 5;

// No usa httpResource: serverErrorInterceptor completa sin emitir cuando falla,
// y un recurso por URL no volveria a consultar el mismo termino (Reintentar no haria nada)
@Service({ autoProvided: false })
export class DrugRagStore {
  private readonly ragService = inject(RagService);

  private readonly _term = signal('');
  readonly $term = this._term.asReadonly();

  private readonly _answer = signal('');
  readonly $answer = this._answer.asReadonly();

  private readonly _loading = signal(false);
  readonly $loading = this._loading.asReadonly();

  private readonly _error = signal(false);
  readonly $error = this._error.asReadonly();

  private readonly _history = signal<string[]>([]);
  readonly $history = this._history.asReadonly();

  readonly $hasResult = computed(() => this._answer().length > 0);
  readonly $isIdle = computed(() => !this._loading() && !this._error() && !this.$hasResult());

  search(term: string) {
    const clean = this.sanitize(term);
    if (!clean || this._loading()) {
      return;
    }

    // Sin duplicados (sin importar mayusculas): la grafia mas reciente queda primero
    this._history.update(list =>
      [clean, ...list.filter(t => t.toLowerCase() !== clean.toLowerCase())].slice(0, MAX_HISTORY)
    );
    this.ask(clean);
  }

  // Repite el ultimo termino sin tocar el historial
  retry() {
    const term = this._term();
    if (!term || this._loading()) {
      return;
    }
    this.ask(term);
  }

  // El historial sobrevive; durante una consulta no hace nada para que una respuesta tardia no repueble la pantalla
  clear() {
    if (this._loading()) {
      return;
    }
    this._term.set('');
    this._answer.set('');
    this._error.set(false);
  }

  private ask(term: string) {
    // Se borra la respuesta anterior: si quedara visible parecería la respuesta del termino nuevo
    this._term.set(term);
    this._answer.set('');
    this._error.set(false);
    this._loading.set(true);

    // serverErrorInterceptor muestra el snackbar y devuelve EMPTY: no hay next ni error, solo complete.
    // Por eso $loading se limpia en finalize y nunca en error
    let answered = false;

    this.ragService.ask(this.compose(term)).pipe(
      finalize(() => {
        this._loading.set(false);
        if (!answered) {
          this._error.set(true);
        }
      })
    ).subscribe({
      next: text => {
        // Un 200 vacio o solo con espacios se trata como fallo
        if (text?.trim()) {
          answered = true;
          this._answer.set(text);
        }
      },
      // finalize ya marca el error; este callback solo evita un error no controlado
      error: () => {}
    });
  }

  // Pregunta corta: message es tambien la consulta de similitud, el texto de instrucciones empeora el embedding
  private compose(term: string) {
    return `${term}: indicaciones, mecanismo de acción, dosis, contraindicaciones y efectos adversos.`;
  }

  // Las llaves se reemplazan: el backend interpola message dentro de un PromptTemplate con {} como delimitadores
  private sanitize(term: string) {
    return term.replace(/[{}]/g, ' ').replace(/\s+/g, ' ').trim().slice(0, MAX_TERM_LENGTH).trim();
  }
}
