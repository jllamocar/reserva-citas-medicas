import { httpResource } from '@angular/common/http';
import { computed, inject, Service } from '@angular/core';
import { Exam } from '../model/exam';
import { Medic } from '../model/medic';
import { Patient } from '../model/patient';
import { ExamService } from '../services/exam.service';
import { MedicService } from '../services/medic.service';
import { PatientService } from '../services/patient.service';

@Service({ autoProvided: false })
export class ConsultWizardStore {
  private readonly patientService = inject(PatientService);
  private readonly medicService = inject(MedicService);
  private readonly examService = inject(ExamService);

  readonly patientsResource = httpResource<Patient[]>(() => this.patientService.resourceUrl, { defaultValue: [] });
  readonly medicsResource = httpResource<Medic[]>(() => this.medicService.resourceUrl, { defaultValue: [] });
  readonly examsResource = httpResource<Exam[]>(() => this.examService.resourceUrl, { defaultValue: [] });

  // value() lanza una excepcion cuando el recurso esta en error (por ejemplo, backend caido)
  readonly $patients = computed(() => this.patientsResource.hasValue() ? this.patientsResource.value() : []);
  readonly $medics = computed(() => this.medicsResource.hasValue() ? this.medicsResource.value() : []);
  readonly $exams = computed(() => this.examsResource.hasValue() ? this.examsResource.value() : []);

  readonly $error = computed(() => this.patientsResource.error() ?? this.medicsResource.error() ?? this.examsResource.error());
}
