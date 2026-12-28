import { Service } from '@angular/core';
import { environment } from '../../environments/environment.development';
import { Medic } from '../model/medic';
import { GenericService } from './generic.service';

@Service()
export class MedicService extends GenericService<Medic>{

    protected override url: string = `${environment.HOST}/v1/medics`;

    saveWithPhoto(medic: Medic, file: File | null){
        return this.http.post(this.url, this.toFormData(medic, file));
    }

    updateWithPhoto(id: number, medic: Medic, file: File | null){
        return this.http.put(`${this.url}/${id}`, this.toFormData(medic, file));
    }

    // No se define Content-Type: el navegador lo agrega con el boundary del multipart
    private toFormData(medic: Medic, file: File | null){
        const formData = new FormData();
        // El Blob le da a la parte medic el tipo application/json que exige el backend
        formData.append('medic', new Blob([JSON.stringify(medic)], { type: 'application/json' }));
        if(file){
            formData.append('file', file);
        }
        return formData;
    }

}
