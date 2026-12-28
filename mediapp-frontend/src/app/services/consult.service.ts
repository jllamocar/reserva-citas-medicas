import { Service } from '@angular/core';
import { environment } from '../../environments/environment.development';
import { Consult } from '../model/consult';
import { ConsultListExamDTO } from '../model/consult-list-exam-dto';
import { ConsultSearchCriteria } from '../model/consult-search-criteria';
import { GenericService } from './generic.service';

@Service()
export class ConsultService extends GenericService<Consult>{

    protected override url: string = `${environment.HOST}/v1/consults`;
    readonly procesureUrl = `${this.url}/callProcedureNative`;

    // Un solo POST: el backend escribe consult, consult_detail y consult_exam en una transaccion
    saveTransactional(dto: ConsultListExamDTO){
        return this.http.post(this.url, dto);
    }

    // Para httpResource: ConsultDetailsDialogComponent carga los examenes al abrirse
    examsUrl(idConsult: number){
        return `${this.url}/${idConsult}/exams`;
    }

    // Devuelve la peticion, no el Observable: la ejecuta el httpResource de ConsultSearchStore
    searchRequest(criteria: ConsultSearchCriteria){
        return { url: `${this.url}/search`, params: { ...criteria } };
    }

    //PDF
    generateReport(){
        return this.http.get(`${this.url}/generateReport`, { responseType: 'blob' });
    }

}
