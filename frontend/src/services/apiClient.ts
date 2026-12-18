import axios, { type InternalAxiosRequestConfig } from "axios";

const baseURL = import.meta.env.VITE_API_BASE_URL ?? "http://localhost:8080/api";

const apiClient = axios.create({
    baseURL: import.meta.env.VITE_API_BASE_URL ?? "http://localhost:8080/api",
    timeout: 15000,
});

const refreshClient = axios.create({
    baseURL,
    timeout: 15000,
});

type RetriableRequestConfig = InternalAxiosRequestConfig & {
    _retry?: boolean;
};

type AuthResponse = {
    accessToken: string;
    refreshToken: string;
};

let refreshPromise: Promise<string> | null = null;

function clearSessionAndRedirect(): void {
    localStorage.removeItem("token");
    localStorage.removeItem("refreshToken");
    localStorage.removeItem("cho2hand.auth.user");

    if (window.location.pathname !== "/login") {
        window.location.href = "/login";
    }
}

async function refreshAccessToken(): Promise<string> {
    const refreshToken = localStorage.getItem("refreshToken");
    if (!refreshToken) {
        throw new Error("No refresh token is available");
    }

    const { data } = await refreshClient.post<AuthResponse>("/auth/refresh", {
        refreshToken,
    });

    localStorage.setItem("token", data.accessToken);
    localStorage.setItem("refreshToken", data.refreshToken);

    return data.accessToken;
}

apiClient.interceptors.request.use((config) => {
    const token = localStorage.getItem("token");
    if (token) config.headers.Authorization = `Bearer ${token}`;
    return config;
});

apiClient.interceptors.response.use(
    (response) => response,
    async (error) => {
        const status = error.response?.status;
        const data = error.response?.data;
        const request = error.config as RetriableRequestConfig | undefined;
        const isIncorrectCurrentPassword =
            request?.url === "/auth/change-password" &&
            data?.error === "Invalid email or password";

        const isAuthEndpoint = [
            "/auth/login",
            "/auth/register",
            "/auth/refresh",
            "/auth/logout",
        ].some((path) => request?.url?.endsWith(path));

        const message =
            data?.message ?? data?.error ?? (error.request ? "Không kết nối được máy chủ" : error.message);

        if (status === 401 && !isIncorrectCurrentPassword && !isAuthEndpoint) {
            if (request && !request?._retry) { 
                request._retry = true;
                try {
                    if (!refreshPromise) {
                        refreshPromise = refreshAccessToken().finally(() => {
                            refreshPromise = null;
                        });
                    }

                    const newAccessToken = await refreshPromise;
                    request.headers.Authorization = `Bearer ${newAccessToken}`;

                    return apiClient(request);
                } catch {
                    clearSessionAndRedirect();
                    return Promise.reject({ status, message, data });
                }
            }

            clearSessionAndRedirect();
        }
        return Promise.reject({ status, message, data });
    }
);

export default apiClient;