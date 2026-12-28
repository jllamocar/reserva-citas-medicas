import { formatDate } from '@angular/common';
import { computed, Service, signal } from '@angular/core';
import { form, maxLength, required, validate } from '@angular/forms/signals';
import { ConsultListExamDTO } from '../../model/consult-list-exam-dto';
import { ConsultRoom } from '../../model/consult-room';
import { Exam } from '../../model/exam';
import { Medic } from '../../model/medic';
import { Patient } from '../../model/patient';
import { MAX_DIAGNOSIS, MAX_TREATMENT } from './consult-wizard.form';

// Consult.consultDate es LocalDateTime: toISOString() agregaria una Z y cambiaria el dia segun la zona horaria
const CONSULT_DATE_FORMAT = "yyyy-MM-dd'T'HH:mm:ss";

const LONG_DATE = new Intl.DateTimeFormat('es-PE', { dateStyle: 'full' });

type ConsultDesignModel = {
  medic: Medic;
  patient: Patient;
  consultDate: Date;
  diagnosis: string;
  treatment: string;
};

const emptyModel = (): ConsultDesignModel => ({
  medic: null,
  patient: null,
  consultDate: null,
  diagnosis: '',
  treatment: ''
});

const startOfToday = () => {
  const today = new Date();
  today.setHours(0, 0, 0, 0);
  return today;
};

// Replica @NotBlank de ConsultDetailDTO: required acepta una cadena de solo espacios
const notBlank = ({ value }: { value: () => string }) =>
  value().trim() ? undefined : { kind: 'blank' };

const notBeforeToday = ({ value }: { value: () => Date }) =>
  !value() || value() >= startOfToday() ? undefined : { kind: 'pastDate' };

// Las reglas replican ConsultDTO y ConsultDetailDTO; el backend sigue siendo quien decide
@Service({ autoProvided: false })
export class ConsultDesignForm {

  readonly today = startOfToday();

  readonly $model = signal<ConsultDesignModel>(emptyModel());

  // Lo que se elige con tarjetas no pasa por un input ligado al formulario
  readonly $exams = signal<Exam[]>([]);
  readonly $room = signal<ConsultRoom>(null);

  readonly $form = form(this.$model, (path) => {

    required(path.medic);

    required(path.patient);

    required(path.consultDate);
    validate(path.consultDate, notBeforeToday);

    required(path.diagnosis);
    validate(path.diagnosis, notBlank);
    maxLength(path.diagnosis, MAX_DIAGNOSIS);

    required(path.treatment);
    validate(path.treatment, notBlank);
    maxLength(path.treatment, MAX_TREATMENT);

  });

  readonly $examIds = computed(() => new Set(this.$exams().map(exam => exam.idExam)));

  readonly $missing = computed(() => {
    const missing: string[] = [];
    const { consultDate } = this.$model();

    if (!this.$form.medic().valid()) missing.push('médico');
    if (!this.$form.patient().valid()) missing.push('paciente');
    if (!consultDate) missing.push('fecha');
    else if (!this.$form.consultDate().valid()) missing.push('fecha desde hoy');
    if (!this.$form.diagnosis().valid()) missing.push('diagnóstico');
    if (!this.$form.treatment().valid()) missing.push('tratamiento');

    return missing;
  });

  readonly $dataComplete = computed(() => this.$missing().length === 0);

  readonly $canSave = computed(() => this.$dataComplete() && !!this.$room());

  readonly $longDate = computed(() => {
    const { consultDate } = this.$model();
    return consultDate ? LONG_DATE.format(consultDate) : '';
  });

  // consult_exam tiene PK compuesta: alternar por id evita enviar un examen repetido
  toggleExam(exam: Exam) {
    this.$exams.update(exams => this.$examIds().has(exam.idExam)
      ? exams.filter(selected => selected.idExam !== exam.idExam)
      : [...exams, exam]);
  }

  value(idUser: number): ConsultListExamDTO {
    const { medic, patient, consultDate, diagnosis, treatment } = this.$model();

    return {
      consult: {
        patient,
        medic,
        user: { idUser },
        numConsult: this.$room().numConsult,
        consultDate: formatDate(consultDate, CONSULT_DATE_FORMAT, 'en-US'),
        details: [{ diagnosis: diagnosis.trim(), treatment: treatment.trim() }]
      },
      lstExam: this.$exams()
    };
  }

  reset() {
    this.$model.set(emptyModel());
    this.$form().reset();
    this.$exams.set([]);
    this.$room.set(null);
  }

}
