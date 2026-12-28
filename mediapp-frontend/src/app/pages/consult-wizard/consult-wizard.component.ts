import { DatePipe, NgClass } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, signal, viewChild } from '@angular/core';
import { FormField } from '@angular/forms/signals';
import { MatAutocompleteModule, MatAutocompleteSelectedEvent } from '@angular/material/autocomplete';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { provideNativeDateAdapter } from '@angular/material/core';
import { MatDatepickerModule } from '@angular/material/datepicker';
import { MatExpansionModule } from '@angular/material/expansion';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatGridListModule } from '@angular/material/grid-list';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatListModule } from '@angular/material/list';
import { MatSelectModule } from '@angular/material/select';
import { MatSnackBar, MatSnackBarModule } from '@angular/material/snack-bar';
import { MatStepper, MatStepperModule } from '@angular/material/stepper';
import { Exam } from '../../model/exam';
import { ConsultService } from '../../services/consult.service';
import { ConsultWizardStore } from '../../store/consult-wizard.store';
import { ConsultWizardForm, MAX_DIAGNOSIS, MAX_TREATMENT } from '../forms/consult-wizard.form';

// TODO: reemplazar por el usuario autenticado cuando el proyecto tenga login
const ID_USER = 1;

@Component({
  imports: [
    DatePipe,
    FormField,
    MatAutocompleteModule,
    MatButtonModule,
    MatCardModule,
    MatDatepickerModule,
    MatExpansionModule,
    MatFormFieldModule,
    MatGridListModule,
    MatIconModule,
    MatInputModule,
    MatListModule,
    MatSelectModule,
    MatSnackBarModule,
    MatStepperModule,
    NgClass
  ],
  providers: [ConsultWizardForm, ConsultWizardStore, provideNativeDateAdapter()],
  selector: 'app-consult-wizard',
  styleUrl: './consult-wizard.component.css',
  templateUrl: './consult-wizard.component.html',
})
export class ConsultWizardComponent {

  protected readonly consultForm = inject(ConsultWizardForm);
  protected readonly consultStore = inject(ConsultWizardStore);

  private readonly consultService = inject(ConsultService);
  private readonly snackBar = inject(MatSnackBar);

  private readonly $stepper = viewChild.required(MatStepper);

  protected readonly maxDiagnosis = MAX_DIAGNOSIS;
  protected readonly maxTreatment = MAX_TREATMENT;

  // Evita un segundo POST mientras el primero sigue en curso
  protected readonly $saving = signal(false);

  // Un examen ya elegido no se ofrece: es la primera barrera contra los duplicados
  protected readonly $filteredExams = computed(() => {
    const query = this.consultForm.$examQuery().trim().toLowerCase();
    const selected = this.consultForm.$exams();

    return this.consultStore.$exams().filter(exam =>
      !selected.some(item => item.idExam === exam.idExam) && exam.nameExam.toLowerCase().includes(query));
  });

  protected readonly examLabel = (exam: Exam | null) => exam?.nameExam ?? '';

  onExamInput(event: Event) {
    this.consultForm.$examQuery.set((event.target as HTMLInputElement).value);
    // Si el texto cambia, deja de corresponder a la opcion elegida antes
    this.consultForm.$examToAdd.set(null);
  }

  onExamSelected(event: MatAutocompleteSelectedEvent) {
    const exam: Exam = event.option.value;
    this.consultForm.$examToAdd.set(exam);
    this.consultForm.$examQuery.set(exam.nameExam);
  }

  // Manual y no matStepperNext: sin numero hay que avisar, no solo quedarse en el paso
  nextManualStep() {
    if (!this.consultForm.$numConsult()) {
      this.notify('Selecciona un numero de consulta');
      return;
    }

    this.$stepper().next();
  }

  save() {
    // El boton ya esta deshabilitado: esta guarda evita que un estado invalido llegue a armar el payload
    if (!this.consultForm.$canSave() || this.$saving()) return;

    this.$saving.set(true);

    this.consultService.saveTransactional(this.consultForm.value(ID_USER)).subscribe({
      next: () => {
        this.$saving.set(false);
        this.consultForm.reset();
        this.$stepper().reset();
        this.notify('SAVED');
      },
      // El backend responde con CustomErrorTemplate: el wizard se queda en el paso para poder corregir
      error: (error: HttpErrorResponse) => {
        this.$saving.set(false);
        this.notify(error.error?.message ?? 'ERROR');
      },
    });
  }

  private notify(message: string) {
    this.snackBar.open(message, 'INFO', { duration: 3000, horizontalPosition: 'left', verticalPosition: 'top' });
  }

}
