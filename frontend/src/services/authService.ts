import type { AuthUser, LoginCredentials } from '../types/auth';
import apiClient from './apiClient';

const USER_KEY = 'cho2hand.auth.user';
const clear = () => ['token', 'refreshToken', USER_KEY].forEach((k) => localStorage.removeItem(k));

export const authService = {
    async login({ email, password }: LoginCredentials): Promise<AuthUser> {
        try {
            const { data } = await apiClient.post('/auth/login', { email, password });
            const user: AuthUser = { id: data.userId, email: data.email, displayName: data.displayName, role: data.role };
            localStorage.setItem('token', data.accessToken);
            localStorage.setItem('refreshToken', data.refreshToken);
            localStorage.setItem(USER_KEY, JSON.stringify(user));
            return user;
        } catch (e) {
            throw new Error((e as { message?: string }).message ?? 'Đăng nhập thất bại');
        }
    },
    getSession(): AuthUser | null {
        try { return JSON.parse(localStorage.getItem(USER_KEY) ?? 'null'); } catch { return null; }
    },
    logout(): void {
        const token = localStorage.getItem('token');
        const refreshToken = localStorage.getItem('refreshToken');
        apiClient.post('/auth/logout', { refreshToken }, { headers: { Authorization: `Bearer ${token}` } }).catch(() => { });
        clear();
    },
};