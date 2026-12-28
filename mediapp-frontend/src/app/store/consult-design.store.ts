import { httpResource } from '@angular/common/http';
import { computed, inject, Service } from '@angular/core';
import { Medic } from '../model/medic';
import { Specialty } from '../model/specialty';
import { SpecialtyService } from '../services/specialty.service';
import { ConsultWizardStore } from './consult-wizard.store';

// Hereda pacientes, medicos y examenes; asi el wizard actual no hace una peticion de mas
@Service({ autoProvided: false })
export class ConsultDesignStore extends ConsultWizardStore {
  private readonly specialtyService = inject(SpecialtyService);

  readonly specialtiesResource = httpResource<Specialty[]>(() => this.specialtyService.resourceUrl, { defaultValue: [] });

  private readonly $specialtyNames = computed(() => {
    const specialties = this.specialtiesResource.hasValue() ? this.specialtiesResource.value() : [];
    return new Map(specialties.map(specialty => [specialty.idSpecialty, specialty.nameSpecialty]));
  });

  // Sin especialidad no se bloquea el wizard: el medico se identifica por su CMP
  medicDetail(medic: Medic) {
    return this.$specialtyNames().get(medic.idSpecialty) ?? this.cmpLabel(medic.cmpMedic);
  }

  // cmpMedic es texto libre: unos valores ya traen el prefijo (CMP000103) y otros no (147852)
  private cmpLabel(cmp: string) {
    return cmp.startsWith('CMP') ? cmp : `CMP ${cmp}`;
  }
}
