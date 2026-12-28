import { AuthMode } from '../app/model/auth-mode';

export const environment = {
    HOST: 'http://localhost:8080',
    RETRY: 3,
    // Debe coincidir con app.auth.mode del backend: si no, todo responde 401
    AUTH_MODE: 'cookie' as AuthMode
};
