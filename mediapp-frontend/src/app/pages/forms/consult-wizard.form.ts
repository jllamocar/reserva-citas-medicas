import { formatDate } from '@angular/common';
import { computed, Service, signal } from '@angular/core';
import { form, maxLength, required, validate } from '@angular/forms/signals';
import { ConsultDetail } from '../../model/consult-detail';
import { ConsultListExamDTO } from '../../model/consult-list-exam-dto';
import { Exam } from '../../model/exam';
import { Medic } from '../../model/medic';
import { Patient } from '../../model/patient';

// Consult.numConsult es @Column(length = 3): C100 tiene 4 caracteres y falla al insertar
export const MAX_CONSULT_NUMBER = 99;

// Replican @Size de ConsultDetailDTO
export const MAX_DIAGNOSIS = 70;
export const MAX_TREATMENT = 150;

// Consult.consultDate es LocalDateTime: toISOString() agregaria una Z y cambiaria el dia segun la zona horaria
const CONSULT_DATE_FORMAT = "yyyy-MM-dd'T'HH:mm:ss";

type ConsultWizardModel = {
  patient: Patient;
  consultDate: Date;
  diagnosis: string;
  treatment: string;
};

const emptyModel = (): ConsultWizardModel => ({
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

// Las reglas replican ConsultDTO y ConsultDetailDTO; el backend sigue siendo quien decide
@Service({ autoProvided: false })
export class ConsultWizardForm {

  // [min] del datepicker: FormField tambien corre su validador, asi una fecha pasada escrita a mano es invalida
  readonly today = startOfToday();

  readonly consultNumbers = Array.from({ length: MAX_CONSULT_NUMBER }, (_, index) => `C${index + 1}`);

  readonly $model = signal<ConsultWizardModel>(emptyModel());

  // Lo que se elige con listas, tarjetas o la grilla no pasa por un input ligado al formulario
  readonly $details = signal<ConsultDetail[]>([]);
  readonly $exams = signal<Exam[]>([]);
  readonly $medic = signal<Medic | null>(null);
  readonly $numConsult = signal('');

  // Estado del autocomplete: lo escrito y la opcion elegida, pendiente de Add Exam
  readonly $examQuery = signal('');
  readonly $examToAdd = signal<Exam | null>(null);

  readonly $form = form(this.$model, (path) => {

    required(path.patient);

    required(path.consultDate);

    required(path.diagnosis);
    validate(path.diagnosis, notBlank);
    maxLength(path.diagnosis, MAX_DIAGNOSIS);

    required(path.treatment);
    validate(path.treatment, notBlank);
    maxLength(path.treatment, MAX_TREATMENT);

  });

  readonly $canAddDetail = computed(() => this.$form.diagnosis().valid() && this.$form.treatment().valid());

  readonly $principalComplete = computed(() =>
    this.$form.patient().valid() && this.$form.consultDate().valid() && this.$details().length > 0 && !!this.$medic());

  readonly $canSave = computed(() => this.$principalComplete() && !!this.$numConsult());

  addDetail() {
    if (!this.$canAddDetail()) return;

    const { diagnosis, treatment } = this.$model();
    this.$details.update(details => [...details, { diagnosis: diagnosis.trim(), treatment: treatment.trim() }]);

    // reset y no solo el valor: si no, los campos vacios mostrarian el error de obligatorio
    this.$form.diagnosis().reset('');
    this.$form.treatment().reset('');
  }

  removeDetail(index: number) {
    this.$details.update(details => details.filter((_, position) => position !== index));
  }

  // consult_exam tiene PK compuesta: un examen repetido seria un error en el backend
  addExam() {
    const exam = this.$examToAdd();
    if (!exam) return;

    if (!this.$exams().some(selected => selected.idExam === exam.idExam)) {
      this.$exams.update(exams => [...exams, exam]);
    }
    this.$examToAdd.set(null);
    this.$examQuery.set('');
  }

  removeExam(idExam: number) {
    this.$exams.update(exams => exams.filter(exam => exam.idExam !== idExam));
  }

  value(idUser: number): ConsultListExamDTO {
    const { patient, consultDate } = this.$model();

    return {
      consult: {
        patient,
        medic: this.$medic(),
        user: { idUser },
        numConsult: this.$numConsult(),
        consultDate: formatDate(consultDate, CONSULT_DATE_FORMAT, 'en-US'),
        details: this.$details()
      },
      lstExam: this.$exams()
    };
  }

  reset() {
    this.$model.set(emptyModel());
    this.$form().reset();
    this.$details.set([]);
    this.$exams.set([]);
    this.$medic.set(null);
    this.$numConsult.set('');
    this.$examToAdd.set(null);
    this.$examQuery.set('');
  }

}
