export interface ILoginRequest {
    username: string;
    password: string;
}

// Respuesta de POST /login/bearer
export interface BearerLoginResponse {
    access_token: string;
    refresh_token: string;
    expires_in: number;
    expires_at: number;
    token_type: string;
}

// Respuesta de GET /auth/user
export interface UserInfo {
    username: string;
}
