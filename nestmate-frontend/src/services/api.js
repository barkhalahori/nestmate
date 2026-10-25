import axios from 'axios';

const API_BASE = 'http://localhost:8080'; //through api-gateway

// ---------- Silent token refresh ----------
// The access token lives 15 minutes. When it expires the backend answers 401.
// Instead of failing, we trade the refresh token for a new access token and
// retry the original request once. The user never notices.

// Shared promise: if several requests fail with 401 at the same moment,
// they all wait for ONE refresh call instead of each firing their own.
let refreshPromise = null;

const forceLogout = () => {
  localStorage.removeItem('token');
  localStorage.removeItem('refreshToken');
  window.location.href = '/login';
};

const refreshAccessToken = () => {
  const refreshToken = localStorage.getItem('refreshToken');
  if (!refreshToken) return Promise.reject(new Error('No refresh token'));

  return axios
    .post(`${API_BASE}/auth/refresh`, { refreshToken })
    .then((res) => {
      localStorage.setItem('token', res.data.accessToken);
      return res.data.accessToken;
    });
};

axios.interceptors.response.use(
  (response) => response, // success: pass through untouched
  async (error) => {
    const original = error.config;
    const status = error.response?.status;

    // Only handle a first-time 401 on a normal API call.
    // /auth/* calls (login, register, refresh) are skipped so a wrong password
    // doesn't trigger a refresh, and a failed refresh can't loop forever.
    const isAuthCall = original?.url?.includes('/auth/');
    if (status !== 401 || !original || original._retry || isAuthCall) {
      return Promise.reject(error);
    }
    original._retry = true;

    try {
      if (!refreshPromise) {
        refreshPromise = refreshAccessToken().finally(() => {
          refreshPromise = null;
        });
      }
      const newToken = await refreshPromise;
      original.headers.Authorization = `Bearer ${newToken}`;
      return axios(original); // retry the original request with the new token
    } catch (refreshError) {
      forceLogout(); // refresh token is dead too: back to login
      return Promise.reject(refreshError);
    }
  }
);

const getAuthHeader = () => ({
  headers: {
    Authorization: `Bearer ${localStorage.getItem('token')}`
  }
});

//Auth
export const register = (data) => axios.post(`${API_BASE}/auth/register`, data);
export const login = (data) => axios.post(`${API_BASE}/auth/login`, data);

// Listings
export const createListing = (data) => axios.post(`${API_BASE}/listings`, data, getAuthHeader());
export const getMyListings = (userId) => axios.get(`${API_BASE}/listings/user/${userId}`, getAuthHeader());

// Matching
export const getMatches = (userId) => axios.get(`http://localhost:8080/match/${userId}`, getAuthHeader());

// Profile
export const saveProfile = (data) => axios.post(`${API_BASE}/profile`, data, getAuthHeader());
export const getProfile = (userId) => axios.get(`${API_BASE}/profile/${userId}`, getAuthHeader());

// Payments
export const createPayment = (data) => axios.post(`http://localhost:8080/payments/create-intent`, data, getAuthHeader());