import { inject, Service, signal } from '@angular/core';
import { Router } from '@angular/router';
import { finalize } from 'rxjs';
import { LoginService } from '../services/login.service';

@Service({ autoProvided: false })
export class LoginStore {
  private readonly loginService = inject(LoginService);
  private readonly router = inject(Router);

  private readonly _loggingIn = signal(false);
  readonly $loggingIn = this._loggingIn.asReadonly();

  login(username: string, password: string) {
    if (this._loggingIn()) {
      return;
    }
    this._loggingIn.set(true);

    // serverErrorInterceptor convierte el error en EMPTY: solo llega complete, nunca error.
    // Por eso $loggingIn se limpia en finalize; y solo se navega si de verdad llego una respuesta
    this.loginService.login(username, password).pipe(
      finalize(() => this._loggingIn.set(false)),
    ).subscribe(() => {
      this.router.navigate(['/pages/dashboard']);
    });
  }
}
