import { DatePipe } from '@angular/common';
import { httpResource } from '@angular/common/http';
import { Component, inject } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule } from '@angular/material/dialog';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { Consult } from '../../model/consult';
import { Exam } from '../../model/exam';
import { ConsultService } from '../../services/consult.service';

// Solo lectura: los datos de la consulta ya llegaron en la busqueda; ConsultDTO no trae los examenes y se piden aparte
@Component({
  selector: 'app-consult-details-dialog',
  imports: [DatePipe, MatButtonModule, MatDialogModule, MatProgressBarModule],
  host: { lang: 'en' },
  template: `
    <h2 mat-dialog-title>Consult details</h2>
    <mat-dialog-content>
      <dl>
        <dt>NUMBER</dt>
        <dd>{{consult.numConsult}}</dd>
        <dt>PATIENT</dt>
        <dd>{{consult.patient.firstName}} {{consult.patient.lastName}}</dd>
        <dt>MEDIC</dt>
        <dd>{{consult.medic.primaryName}} {{consult.medic.surname}}</dd>
        <dt>DATE</dt>
        <dd>{{consult.consultDate | date:'dd/MM/yyyy HH:mm'}}</dd>
      </dl>

      @for (detail of consult.details; track $index) {
        <dl>
          <dt>DIAGNOSIS</dt>
          <dd>{{detail.diagnosis}}</dd>
          <dt>TREATMENT</dt>
          <dd>{{detail.treatment}}</dd>
        </dl>
      }

      <h3>EXAMS</h3>
      @if (examsResource.isLoading()) {
        <mat-progress-bar mode="indeterminate" aria-label="Cargando exámenes"></mat-progress-bar>
      } @else if (examsResource.error()) {
        <p class="invalid" lang="es" role="alert">No se pudieron cargar los exámenes.</p>
      } @else {
        <ul>
          @for (exam of examsResource.value(); track exam.idExam) {
            <li>{{exam.nameExam}}</li>
          } @empty {
            <li lang="es">Sin exámenes solicitados.</li>
          }
        </ul>
      }
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button mat-dialog-close>Close</button>
    </mat-dialog-actions>
  `,
  styles: `
    dl{
      display: grid;
      grid-template-columns: max-content 1fr;
      gap: 4px 16px;
      margin: 0 0 16px;
    }

    dt{
      font-weight: 600;
    }

    dd{
      margin: 0;
    }

    h3{
      margin: 0 0 8px;
      font-size: inherit;
      font-weight: 600;
    }

    ul{
      margin: 0;
      padding-left: 20px;
    }

    .invalid{
      margin: 0;
      color: var(--mat-sys-error);
    }
  `,
})
export class ConsultDetailsDialogComponent {
  private readonly consultService = inject(ConsultService);

  protected readonly consult = inject<Consult>(MAT_DIALOG_DATA);
  protected readonly examsResource = httpResource<Exam[]>(() => this.consultService.examsUrl(this.consult.idConsult), { defaultValue: [] });
}
