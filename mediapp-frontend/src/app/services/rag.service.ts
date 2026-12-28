import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Service } from '@angular/core';
import { environment } from '../../environments/environment.development';

// No extiende GenericService: /v1/rag no es un CRUD, solo responde preguntas sobre el libro de farmacologia
@Service()
export class RagService {

    private readonly http = inject(HttpClient);
    private readonly url = `${environment.HOST}/v1/rag`;

    // RAGController.ragPDF devuelve ResponseEntity<String>: text/plain, no JSON
    ask(message: string) {
        const params = new HttpParams().set('message', message);

        return this.http.get(this.url, { params, responseType: 'text' });
    }

}
