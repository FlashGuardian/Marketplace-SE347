import type { AuthUser, LoginCredentials, RegisterCredentials } from '../types/auth';
import apiClient from './apiClient';

const USER_KEY = 'cho2hand.auth.user';
const clear = () => ['token', 'refreshToken', USER_KEY].forEach((k) => localStorage.removeItem(k));

interface AuthResponse {
    userId: number;
    email: string;
    displayName: string;
    role: AuthUser['role'];
    accessToken: string;
    refreshToken: string;
}

function saveSession(data: AuthResponse): AuthUser {
    const user: AuthUser = {
        id: data.userId,
        email: data.email,
        displayName: data.displayName,
        role: data.role,
    };
    localStorage.setItem('token', data.accessToken);
    localStorage.setItem('refreshToken', data.refreshToken);
    localStorage.setItem(USER_KEY, JSON.stringify(user));
    return user;
}

function getErrorMessage(error: unknown, fallback: string): string {
    const e = error as {
        status?: number;
        message?: string;
        data?: { error?: string; fields?: Record<string, string> };
        response?: { status?: number; data?: { error?: string; fields?: Record<string, string> } };
    };
    const status = e?.status ?? e?.response?.status;
    const data = e?.data ?? e?.response?.data;
    if (status === 409) {
        if (data?.error?.toLowerCase().includes('email')) return 'Email này đã được đăng ký.';
        if (data?.error?.toLowerCase().includes('phone')) return 'Số điện thoại này đã được đăng ký.';
    }
    if (status === 400 && data?.fields) {
        const field = Object.keys(data.fields)[0];
        if (field === 'fullName') return 'Họ và tên không hợp lệ.';
        if (field === 'email') return 'Email không hợp lệ.';
        if (field === 'phone') return 'Số điện thoại phải có từ 9 đến 15 chữ số.';
        if (field === 'password') return 'Mật khẩu phải có từ 8 đến 72 ký tự.';
    }
    if (status === undefined) return 'Không kết nối được máy chủ. Vui lòng thử lại.';
    return data?.error ?? e?.message ?? fallback;
}

export const authService = {
    async login({ email, password }: LoginCredentials): Promise<AuthUser> {
        try {
            const { data } = await apiClient.post<AuthResponse>('/auth/login', { email, password });
            return saveSession(data);
        } catch (error) {
            const status = (error as { status?: number } | null)?.status;

            if (status === 401) {
                throw new Error('Email hoặc mật khẩu không chính xác.');
            }

            throw new Error(getErrorMessage(error, 'Đăng nhập thất bại.'));
        }
    },
    async register(credentials: RegisterCredentials): Promise<AuthUser> {
        try {
            const { data } = await apiClient.post<AuthResponse>('/auth/register', {
                fullName: credentials.fullName.trim(),
                email: credentials.email.trim(),
                phone: credentials.phone.trim(),
                password: credentials.password,
            });
            return saveSession(data);
        } catch (error) {
            throw new Error(getErrorMessage(error, 'Đăng ký thất bại.'));
        }
    },
    getSession(): AuthUser | null {
        try { return JSON.parse(localStorage.getItem(USER_KEY) ?? 'null'); } catch { return null; }
    },
    updateDisplayName(displayName: string): void {
        const user = this.getSession();
        if (!user) return;
        localStorage.setItem(USER_KEY, JSON.stringify({ ...user, displayName }));
    },
    logout(): void {
        const token = localStorage.getItem('token');
        const refreshToken = localStorage.getItem('refreshToken');
        apiClient.post('/auth/logout', { refreshToken }, { headers: { Authorization: `Bearer ${token}` } }).catch(() => { });
        clear();
    },
};