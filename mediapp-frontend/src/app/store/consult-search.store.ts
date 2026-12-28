import { httpResource } from '@angular/common/http';
import { computed, inject, Service, signal } from '@angular/core';
import { Consult } from '../model/consult';
import { ConsultSearchCriteria } from '../model/consult-search-criteria';
import { ConsultService } from '../services/consult.service';

@Service({ autoProvided: false })
export class ConsultSearchStore {
  private readonly consultService = inject(ConsultService);

  // undefined = todavia no se busco: httpResource no hace peticion hasta que el usuario pulsa Search
  private readonly $criteria = signal<ConsultSearchCriteria | undefined>(undefined);

  readonly consultsResource = httpResource<Consult[]>(() => {
    const criteria = this.$criteria();
    return criteria ? this.consultService.searchRequest(criteria) : undefined;
  }, { defaultValue: [] });

  // value() lanza una excepcion cuando el recurso esta en error (por ejemplo, backend caido)
  readonly $consults = computed(() => this.consultsResource.hasValue() ? this.consultsResource.value() : []);

  readonly $loading = this.consultsResource.isLoading;
  readonly $searched = computed(() => this.$criteria() !== undefined);
  readonly $searchError = this.consultsResource.error;

  // Siempre un objeto nuevo: repetir los mismos filtros vuelve a consultar, asi se reintenta tras un error
  search(criteria: ConsultSearchCriteria) {
    this.$criteria.set({ ...criteria });
  }
}
