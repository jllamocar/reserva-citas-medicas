import { httpResource } from '@angular/common/http';
import { computed, inject, Service } from '@angular/core';
import { Specialty } from '../model/specialty';
import { SpecialtyService } from '../services/specialty.service';

@Service({ autoProvided: false })
export class SpecialtyStore {
  private readonly specialtyService = inject(SpecialtyService);

  readonly specialtiesResource = httpResource<Specialty[]>(() => this.specialtyService.resourceUrl, { defaultValue: [] });

  // value() lanza una excepcion cuando el recurso esta en error (por ejemplo, backend caido)
  readonly $specialties = computed(() => this.specialtiesResource.hasValue() ? this.specialtiesResource.value() : []);
  readonly $loading = this.specialtiesResource.isLoading;
  readonly $error = this.specialtiesResource.error;

  reload() {
    this.specialtiesResource.reload();
  }
}
