import { HttpClient } from '@angular/common/http';
import { inject, Service } from '@angular/core';
import { map, Observable, tap } from 'rxjs';
import { environment } from '../../environments/environment.development';
import { TOKEN_NAME } from '../model/auth-mode';
import { BearerLoginResponse, ILoginRequest } from '../model/login';

// La unica clase que conoce las dos formas de autenticarse (cookie y bearer)
@Service()
export class LoginService {

    private readonly http = inject(HttpClient);

    private readonly loginUrl = `${environment.HOST}/login`;
    private readonly bearerLoginUrl = `${environment.HOST}/login/bearer`;
    private readonly logoutUrl = `${environment.HOST}/auth/logout`;

    // Publica: DashboardStore la consume con httpResource, que necesita la URL y no un Observable
    readonly userInfoUrl = `${environment.HOST}/auth/user`;

    login(username: string, password: string): Observable<boolean> {
        const body: ILoginRequest = { username, password };

        if (environment.AUTH_MODE === 'bearer') {
            return this.http.post<BearerLoginResponse>(this.bearerLoginUrl, body).pipe(
                tap(response => sessionStorage.setItem(TOKEN_NAME, response.access_token)),
                map(() => true),
            );
        }

        // cookie: el token nunca llega a JavaScript
        return this.http.post<boolean>(this.loginUrl, body);
    }

    // Limpia sessionStorage siempre, tambien en modo cookie: evita un token viejo si el modo cambio
    logout() {
        return this.http.get<void>(this.logoutUrl).pipe(
            tap(() => sessionStorage.removeItem(TOKEN_NAME)),
        );
    }
}
