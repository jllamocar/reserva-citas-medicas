import { DatePipe } from '@angular/common';
import { afterNextRender, Component, effect, ElementRef, inject, Injector, signal, viewChild } from '@angular/core';
import { FormField, FormRoot } from '@angular/forms/signals';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MedibotForm } from '../../../pages/forms/medibot.form';
import { MedibotStore } from '../../../store/medibot.store';
import { MedibotPartsPipe } from './medibot-parts.pipe';

interface QuickQuestion {
  icon: string;
  text: string;
}

// Chat flotante del asistente: vive en LayoutComponent, asi conserva la conversacion al navegar
@Component({
  selector: 'app-medibot',
  host: { lang: 'es' },
  imports: [
    DatePipe,
    FormField,
    FormRoot,
    MatButtonModule,
    MatFormFieldModule,
    MatIconModule,
    MatInputModule,
    MatProgressSpinnerModule,
    MedibotPartsPipe
  ],
  providers: [MedibotStore, MedibotForm],
  styleUrl: './medibot.component.css',
  templateUrl: './medibot.component.html',
})
export class MedibotComponent {

  protected readonly store = inject(MedibotStore);
  protected readonly medibotForm = inject(MedibotForm);
  private readonly injector = inject(Injector);

  private readonly input = viewChild<ElementRef<HTMLInputElement>>('messageInput');
  private readonly fab = viewChild<ElementRef<HTMLButtonElement>>('fabButton');
  private readonly messageLog = viewChild<ElementRef<HTMLElement>>('messageLog');

  protected readonly $open = signal(false);

  // Hora del saludo: se fija al abrir un chat nuevo
  protected readonly $greetingTime = signal(new Date());

  protected readonly quickQuestions: QuickQuestion[] = [
    { icon: 'person_add', text: '¿Cómo registro un nuevo médico?' },
    { icon: 'edit', text: '¿Cómo actualizar los datos de un médico?' },
    { icon: 'delete', text: '¿Cómo eliminar un médico?' },
    { icon: 'search', text: '¿Cómo buscar un médico?' },
  ];

  constructor() {
    // Mantiene visible el ultimo mensaje, tambien cuando llega la respuesta del backend
    effect(() => {
      this.store.$messages();
      this.store.$loading();
      this.afterRender(() => this.scrollToBottom());
    });

    // El input queda deshabilitado mientras se espera: el foco pasa al registro y vuelve al input al terminar
    effect(() => {
      const loading = this.store.$loading();
      if (!this.$open()) {
        return;
      }
      this.afterRender(() => (loading ? this.messageLog() : this.input())?.nativeElement.focus());
    });
  }

  open() {
    if (!this.store.$started()) {
      this.$greetingTime.set(new Date());
    }
    this.$open.set(true);
    this.afterRender(() => this.input()?.nativeElement.focus());
  }

  // Minimizar conserva la conversacion
  minimize() {
    this.$open.set(false);
    this.afterRender(() => this.fab()?.nativeElement.focus());
  }

  // Cerrar descarta la conversacion y cancela la peticion en curso
  close() {
    this.store.clear();
    this.medibotForm.reset();
    this.minimize();
  }

  ask(text: string) {
    this.store.send(text);
  }

  send() {
    if (this.medibotForm.isInvalid() || this.store.$loading()) {
      return;
    }
    this.ask(this.medibotForm.value());
    this.medibotForm.reset();
  }

  private scrollToBottom() {
    const el = this.messageLog()?.nativeElement;
    if (el) {
      el.scrollTop = el.scrollHeight;
    }
  }

  private afterRender(fn: () => void) {
    afterNextRender(fn, { injector: this.injector });
  }

}

