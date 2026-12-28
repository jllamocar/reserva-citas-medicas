import { HttpErrorResponse } from '@angular/common/http';
import { afterNextRender, Component, ElementRef, inject, Injector, signal, viewChild } from '@angular/core';
import { FormField } from '@angular/forms/signals';
import { MatButtonModule } from '@angular/material/button';
import { MatCheckboxModule } from '@angular/material/checkbox';
import { DateAdapter, MAT_DATE_LOCALE, provideNativeDateAdapter } from '@angular/material/core';
import { MatDatepickerIntl, MatDatepickerModule } from '@angular/material/datepicker';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { MatSnackBar, MatSnackBarModule } from '@angular/material/snack-bar';
import { MatStepper, MatStepperModule } from '@angular/material/stepper';
import { CONSULT_ROOMS } from '../../model/consult-room';
import { ConsultService } from '../../services/consult.service';
import { ConsultDesignStore } from '../../store/consult-design.store';
import { ConsultDesignForm } from '../forms/consult-design.form';
import { MAX_DIAGNOSIS, MAX_TREATMENT } from '../forms/consult-wizard.form';
import { DayFirstDateAdapter } from './day-first-date.adapter';
import { SpanishDatepickerIntl } from './spanish-datepicker-intl';

// TODO: reemplazar por el usuario autenticado cuando el proyecto tenga login
const ID_USER = 1;

@Component({
  // lang: index.html declara en y esta pantalla esta en espanol; sin esto un lector la pronuncia en ingles
  host: { class: 'consult-design-theme', lang: 'es' },
  imports: [
    FormField,
    MatButtonModule,
    MatCheckboxModule,
    MatDatepickerModule,
    MatFormFieldModule,
    MatIconModule,
    MatInputModule,
    MatSelectModule,
    MatSnackBarModule,
    MatStepperModule
  ],
  providers: [
    ConsultDesignForm,
    ConsultDesignStore,
    provideNativeDateAdapter(),
    { provide: DateAdapter, useClass: DayFirstDateAdapter },
    { provide: MAT_DATE_LOCALE, useValue: 'es-PE' },
    { provide: MatDatepickerIntl, useClass: SpanishDatepickerIntl }
  ],
  selector: 'app-consult-design',
  styleUrl: './consult-design.component.css',
  templateUrl: './consult-design.component.html',
})
export class ConsultDesignComponent {

  protected readonly consultForm = inject(ConsultDesignForm);
  protected readonly consultStore = inject(ConsultDesignStore);

  private readonly consultService = inject(ConsultService);
  private readonly injector = inject(Injector);
  private readonly snackBar = inject(MatSnackBar);

  private readonly $stepper = viewChild.required(MatStepper);
  private readonly $successHeading = viewChild<ElementRef<HTMLElement>>('successHeading');

  protected readonly consultRooms = CONSULT_ROOMS;
  protected readonly maxDiagnosis = MAX_DIAGNOSIS;
  protected readonly maxTreatment = MAX_TREATMENT;

  // Evita un segundo POST mientras el primero sigue en curso
  protected readonly $saving = signal(false);
  protected readonly $confirmed = signal(false);

  save() {
    // El boton ya esta deshabilitado: esta guarda evita que un estado invalido llegue a armar el payload
    if (!this.consultForm.$canSave() || this.$saving() || this.$confirmed()) return;

    this.$saving.set(true);

    this.consultService.saveTransactional(this.consultForm.value(ID_USER)).subscribe({
      next: () => {
        this.$saving.set(false);
        this.$confirmed.set(true);
        // El boton que tenia el foco desaparece: sin esto, un lector de pantalla pierde su posicion
        afterNextRender(() => this.$successHeading()?.nativeElement.focus(), { injector: this.injector });
      },
      // El backend responde con CustomErrorTemplate: el wizard se queda en el paso para poder reintentar
      error: (error: HttpErrorResponse) => {
        this.$saving.set(false);
        this.snackBar.open(error.error?.message ?? 'ERROR', 'INFO', { duration: 3000, horizontalPosition: 'left', verticalPosition: 'top' });
      },
    });
  }

  registerAnother() {
    this.consultForm.reset();
    this.$confirmed.set(false);
    this.$stepper().reset();
  }

}
