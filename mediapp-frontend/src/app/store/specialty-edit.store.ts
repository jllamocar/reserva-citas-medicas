import { httpResource } from '@angular/common/http';
import { computed, inject, Service, signal } from '@angular/core';
import { Specialty } from '../model/specialty';
import { SpecialtyService } from '../services/specialty.service';

@Service({ autoProvided: false })
export class SpecialtyEditStore {
  private readonly specialtyService = inject(SpecialtyService);
  readonly $id = signal<number | null>(null);

  private readonly $specialtyRequest = computed(() => {
    const id = this.$id();
    return id ? `${this.specialtyService.resourceUrl}/${id}` : null;
  });

  readonly specialtyResource = httpResource<Specialty>(() => this.$specialtyRequest());

  setId(id: number | null) {
    this.$id.set(id);
  }
}
