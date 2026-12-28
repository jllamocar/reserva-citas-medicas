import { HttpClient } from '@angular/common/http';
import { inject, Service } from '@angular/core';
import { environment } from '../../environments/environment.development';
import { MedibotRequest } from '../model/medibot-request';
import { MedibotResponse } from '../model/medibot-response';

// No extiende GenericService: el asistente no es un CRUD, solo tiene un POST
@Service()
export class MedibotService {

    private readonly http = inject(HttpClient);
    private readonly url = `${environment.HOST}/v1/medibot`;

    ask(request: MedibotRequest){
        return this.http.post<MedibotResponse>(this.url, request);
    }

}
