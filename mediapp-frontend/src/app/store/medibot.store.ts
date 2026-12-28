import { computed, inject, Service, signal } from '@angular/core';
import { defaultIfEmpty, Subscription } from 'rxjs';
import { MedibotMessage } from '../model/medibot-message';
import { MedibotService } from '../services/medibot.service';

// Mensaje que se pinta en el chat; error = burbuja de fallo, no se reenvia al backend
export interface MedibotChatMessage {
  role: 'user' | 'assistant';
  content: string;
  time: Date;
  error?: boolean;
}

// Solo los ultimos turnos: el backend acepta hasta 20
const MAX_HISTORY = 20;

// No usa httpResource: cada envio es un POST que agrega mensajes, no una lectura reactiva
@Service({ autoProvided: false })
export class MedibotStore {
  private readonly medibotService = inject(MedibotService);

  private readonly _messages = signal<MedibotChatMessage[]>([]);
  readonly $messages = this._messages.asReadonly();

  private readonly _loading = signal(false);
  readonly $loading = this._loading.asReadonly();

  readonly $started = computed(() => this._messages().length > 0);

  // Peticion en curso: se cancela al cerrar el chat para que su respuesta no aparezca en un chat nuevo
  private request?: Subscription;

  send(text: string) {
    const message = text.trim();
    if (!message || this._loading()) {
      return;
    }

    // El historial se toma antes de agregar el mensaje nuevo y sin las burbujas de error
    const history: MedibotMessage[] = this._messages()
      .filter(m => !m.error)
      .slice(-MAX_HISTORY)
      .map(m => ({ role: m.role, content: m.content }));

    this.add({ role: 'user', content: message, time: new Date() });
    this._loading.set(true);

    // serverErrorInterceptor captura el error y completa sin emitir: null significa que fallo
    this.request = this.medibotService.ask({ message, history }).pipe(defaultIfEmpty(null)).subscribe({
      next: response => {
        if (response?.reply) {
          this.add({ role: 'assistant', content: response.reply, time: new Date() });
        } else {
          this.addError();
        }
        this._loading.set(false);
      },
      error: () => {
        this.addError();
        this._loading.set(false);
      }
    });
  }

  clear() {
    this.request?.unsubscribe();
    this._loading.set(false);
    this._messages.set([]);
  }

  private add(message: MedibotChatMessage) {
    this._messages.update(list => [...list, message]);
  }

  private addError() {
    this.add({ role: 'assistant', content: 'No pude obtener una respuesta. Inténtalo de nuevo.', time: new Date(), error: true });
  }
}
