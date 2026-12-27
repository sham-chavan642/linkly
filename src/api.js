import axios from "axios";

const api = axios.create({ baseURL: "/api" });

api.interceptors.request.use((config) => {
  const token = localStorage.getItem("smarturl-token") || sessionStorage.getItem("smarturl-token");
  if (token) config.headers.Authorization = `Bearer ${token}`;
  return config;
});

api.interceptors.response.use(
  (response) => response,
  (error) => {
    if (error.response?.status === 401) {
      localStorage.removeItem("smarturl-token");
      sessionStorage.removeItem("smarturl-token");
      if (window.location.pathname.startsWith("/app")) window.location.assign("/login");
    }
    return Promise.reject(error);
  },
);

export function getErrorMessage(error) {
  const data = error?.response?.data;
  if (typeof data === "string" && data.trim()) return data;
  const message = data?.message || data?.error;
  if (typeof message === "string" && message.trim()) return message;
  if (error?.request && !error.response) return "Unable to reach the server. Check your connection and try again.";
  return "Something went wrong. Please try again.";
}

export default api;
