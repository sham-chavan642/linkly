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
  return error.response?.data?.message || error.response?.data?.error || "Something went wrong. Please try again.";
}

export default api;
