// cookie: el token viaja en una cookie HttpOnly (recomendado). bearer: el token va en Authorization (didactico)
export type AuthMode = 'cookie' | 'bearer';

// Clave de sessionStorage donde se guarda el token en modo bearer
export const TOKEN_NAME = 'access_token';
