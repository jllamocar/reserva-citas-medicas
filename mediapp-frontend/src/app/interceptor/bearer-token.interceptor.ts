import { HttpInterceptorFn } from '@angular/common/http';
import { environment } from '../../environments/environment.development';
import { TOKEN_NAME } from '../model/auth-mode';

// Solo en modo bearer: agrega el header Authorization con el token de sessionStorage
export const bearerTokenInterceptor: HttpInterceptorFn = (req, next) => {
    if (environment.AUTH_MODE !== 'bearer') {
        return next(req);
    }

    const token = sessionStorage.getItem(TOKEN_NAME);
    if (!token) {
        return next(req);
    }

    const cloned = req.clone({ setHeaders: { Authorization: `Bearer ${token}` } });
    return next(cloned);
};
