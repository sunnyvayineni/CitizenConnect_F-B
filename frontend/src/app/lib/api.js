const API_BASE_URL = (import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080/api').replace(/\/$/, '');

function extractApiError(payload, response) {
  if (payload && typeof payload === 'object') {
    return payload.message || payload.error || payload.detail || `Request failed with status ${response.status}`;
  }
  if (typeof payload === 'string' && payload.trim()) {
    return payload;
  }
  return `Request failed with status ${response.status}`;
}

function savedToken() {
  try {
    return JSON.parse(localStorage.getItem('cc_user'))?.token;
  } catch {
    return undefined;
  }
}

async function request(path, options = {}) {
  const token = savedToken();
  const response = await fetch(`${API_BASE_URL}${path}`, {
    headers: {
      'Content-Type': 'application/json',
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
    },
    ...options,
  });

  const contentType = response.headers.get('content-type') || '';
  const payload = contentType.includes('application/json') ? await response.json() : await response.text();

  if (response.status === 401 && token) {
    // The session ended (or the server restarted): sign in again
    localStorage.removeItem('cc_user');
    window.location.assign('/signin');
  }

  if (!response.ok) {
    throw new Error(extractApiError(payload, response));
  }

  return payload;
}

export const api = {
  auth: {
    login: (body) => request('/auth/login', { method: 'POST', body: JSON.stringify(body) }),
    register: (body) => request('/auth/register', { method: 'POST', body: JSON.stringify(body) }),
    google: (body) => request('/auth/google', { method: 'POST', body: JSON.stringify(body) }),
    completeOnboarding: (body) => request('/auth/onboarding', { method: 'POST', body: JSON.stringify(body) }),
  },
  issues: {
    mine: () => request('/issues/mine'),
    all: () => request('/issues'),
    create: (body) => request('/issues', { method: 'POST', body: JSON.stringify(body) }),
    upvote: (issueId) => request(`/issues/${issueId}/upvote`, { method: 'POST' }),
    updateStatus: (issueId, status) =>
      request(`/issues/${issueId}/status`, {
        method: 'PATCH',
        body: JSON.stringify({ status }),
      }),
    addResponse: (issueId, body) => request(`/issues/${issueId}/responses`, { method: 'POST', body: JSON.stringify(body) }),
  },
  announcements: {
    all: () => request('/announcements'),
    create: (body) => request('/announcements', { method: 'POST', body: JSON.stringify(body) }),
  },
  feedback: {
    create: (body) => request('/feedback', { method: 'POST', body: JSON.stringify(body) }),
  },
  admin: {
    users: () => request('/admin/users'),
    updateUserStatus: (userId, status) =>
      request(`/admin/users/${userId}/status`, {
        method: 'PATCH',
        body: JSON.stringify({ status }),
      }),
    updateUserRole: (userId, role) =>
      request(`/admin/users/${userId}/role`, {
        method: 'PATCH',
        body: JSON.stringify({ role }),
      }),
  },
};
