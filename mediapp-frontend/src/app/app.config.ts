import { ApplicationConfig, provideBrowserGlobalErrorListeners } from '@angular/core';
import { provideRouter } from '@angular/router';
import { routes } from './app.routes';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { serverErrorInterceptor } from './interceptor/server-error.interceptor';
import { credentialsInterceptor } from './interceptor/credentials.interceptor';
import { bearerTokenInterceptor } from './interceptor/bearer-token.interceptor';

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    provideRouter(routes),
    provideHttpClient(
      // El orden importa: serverErrorInterceptor va al final para envolver a los que modifican la peticion
      withInterceptors([credentialsInterceptor, bearerTokenInterceptor, serverErrorInterceptor])
    )
  ]
};
