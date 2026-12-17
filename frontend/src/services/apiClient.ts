import axios from "axios";

const apiClient = axios.create({
    baseURL: import.meta.env.VITE_API_BASE_URL ?? "http://localhost:8080/api",
    timeout: 15000,
});

apiClient.interceptors.request.use((config) => {
    const token = localStorage.getItem("token");
    if (token) config.headers.Authorization = `Bearer ${token}`;
    return config;
});

apiClient.interceptors.response.use(
    (response) => response,
    (error) => {
        const status = error.response?.status;
        const data = error.response?.data;
        const isIncorrectCurrentPassword =
            error.config?.url === "/auth/change-password" && data?.error === "Invalid email or password";
        const message =
            data?.message ?? data?.error ?? (error.request ? "Không kết nối được máy chủ" : error.message);

        if (status === 401 && !isIncorrectCurrentPassword && window.location.pathname !== "/login") {
            localStorage.removeItem("token");
            localStorage.removeItem("refreshToken");
            localStorage.removeItem("cho2hand.auth.user");
            window.location.href = "/login";
        }
        return Promise.reject({ status, message, data });
    }
);

export default apiClient;