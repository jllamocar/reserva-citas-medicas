import { httpResource } from '@angular/common/http';
import { computed, inject, Service } from '@angular/core';
import { Medic } from '../model/medic';
import { MedicService } from '../services/medic.service';

@Service({ autoProvided: false })
export class MedicStore {
  private readonly medicService = inject(MedicService);

  readonly medicsResource = httpResource<Medic[]>(() => this.medicService.resourceUrl, { defaultValue: [] });

  // value() lanza una excepcion cuando el recurso esta en error (por ejemplo, backend caido)
  readonly $medics = computed(() => this.medicsResource.hasValue() ? this.medicsResource.value() : []);
  readonly $loading = this.medicsResource.isLoading;
  readonly $error = this.medicsResource.error;

  reload() {
    this.medicsResource.reload();
  }
}
