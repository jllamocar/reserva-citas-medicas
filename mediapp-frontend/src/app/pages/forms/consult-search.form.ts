import { formatDate } from '@angular/common';
import { computed, Service, signal } from '@angular/core';
import { form, validate } from '@angular/forms/signals';
import { ConsultSearchCriteria } from '../../model/consult-search-criteria';

// El backend recibe LocalDate: toISOString() cambiaria el dia segun la zona horaria
const SEARCH_DATE_FORMAT = 'yyyy-MM-dd';

type PatientSearchModel = {
  dni: string;
  fullName: string;
};

type DatesSearchModel = {
  from: Date;
  to: Date;
};

// Un formulario por recuadro: cada boton Search envia solo los campos de su recuadro.
// Todos los campos son opcionales; solo el rango replica una regla del backend (from > to es un 400)
@Service({ autoProvided: false })
export class ConsultSearchForm {

  readonly $patientModel = signal<PatientSearchModel>({ dni: '', fullName: '' });
  readonly $datesModel = signal<DatesSearchModel>({ from: null, to: null });

  readonly $patientForm = form(this.$patientModel);

  readonly $datesForm = form(this.$datesModel, (path) => {

    validate(path.to, ({ value, valueOf }) => {
      const from = valueOf(path.from);
      return from && value() && from > value() ? { kind: 'dateRange' } : undefined;
    });

  });

  readonly $rangeInvalid = computed(() => this.$datesForm.to().errors().some(error => error.kind === 'dateRange'));

  // Las dos fechas comparten un solo campo en pantalla, asi que tambien comparten un solo mensaje
  readonly $datesError = computed(() => {
    const from = this.$datesForm.from();
    const to = this.$datesForm.to();

    if (!from.touched() && !to.touched()) return '';
    if (this.$rangeInvalid()) return 'La fecha final debe ser igual o posterior a la inicial';
    return from.invalid() || to.invalid() ? 'Escribe una fecha válida (dd/mm/aaaa)' : '';
  });

  // Solo viajan los filtros con valor: HttpParams convertiria null en el texto "null"
  patientValue(): ConsultSearchCriteria {
    const dni = this.$patientModel().dni.trim();
    const fullName = this.$patientModel().fullName.trim();

    return {
      ...(dni && { dni }),
      ...(fullName && { fullName })
    };
  }

  datesValue(): ConsultSearchCriteria {
    const { from, to } = this.$datesModel();

    return {
      ...(from && { from: formatDate(from, SEARCH_DATE_FORMAT, 'en-US') }),
      ...(to && { to: formatDate(to, SEARCH_DATE_FORMAT, 'en-US') })
    };
  }

}
