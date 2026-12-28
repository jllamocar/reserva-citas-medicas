import { HttpInterceptorFn } from '@angular/common/http';

// Sin withCredentials el navegador no envia ni guarda la cookie jwt entre :4200 y :8080
export const credentialsInterceptor: HttpInterceptorFn = (req, next) => {
    const cloned = req.clone({ withCredentials: true });
    return next(cloned);
};
