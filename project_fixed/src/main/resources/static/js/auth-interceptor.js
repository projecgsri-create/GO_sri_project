// Global Auth Interceptor and Multi-Tab Refresh Manager
(function() {
    const HOME_RIDER = '/homepage.html';
    const HOME_CAPTAIN = '/captain_homepage.html';

    // Utility to read cookie
    function getCookie(name) {
        let nameEQ = name + "=";
        let ca = document.cookie.split(';');
        for (let i = 0; i < ca.length; i++) {
            let c = ca[i];
            while (c.charAt(0) === ' ') c = c.substring(1, c.length);
            if (c.indexOf(nameEQ) === 0) return c.substring(nameEQ.length, c.length);
        }
        return null;
    }

    // Function to handle redirection on session expiration
    function handleRedirect() {
        const path = window.location.pathname.toLowerCase();
        if (path.includes('login') || path.includes('sign-in') || path.includes('signin')) {
            return;
        }

        const searchParams = new URLSearchParams(window.location.search);
        const source = searchParams.get('source');

        if (path.includes('captain') || path.includes('dashboard') || source === 'captain') {
            window.location.href = '/CaptainLoginpage.html?error=sessionExpired';
        } else if (path.includes('rider') || path.includes('homepage') || path.includes('booking') || path.includes('tracking') || source === 'rider') {
            window.location.href = '/RiderLoginpage.html?error=sessionExpired';
        } else {
            if (sessionStorage.getItem('captainEmail') && !sessionStorage.getItem('riderEmail')) {
                window.location.href = '/CaptainLoginpage.html?error=sessionExpired';
            } else {
                window.location.href = '/RiderLoginpage.html?error=sessionExpired';
            }
        }
    }

    let refreshInProgress = null;

    // Perform refresh token request with multi-tab locking
    async function doRefreshToken() {
        if (refreshInProgress) {
            return refreshInProgress;
        }

        const executeRefresh = async () => {
            try {
                // Check if another tab just refreshed it
                const expiry = getCookie("jwt_expiry");
                if (expiry && parseInt(expiry, 10) - Date.now() > 60000) {
                    return true;
                }

                const resp = await originalFetch('/auth/refresh', {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' }
                });

                if (resp.ok) {
                    const data = await resp.json().catch(() => null);
                    if (data && data.status === 'success') {
                        return true;
                    }
                }
                return false;
            } catch (err) {
                console.warn("Silent refresh failed:", err);
                return false;
            } finally {
                refreshInProgress = null;
            }
        };

        // Multi-tab synchronization using Web Locks API if supported
        if (navigator.locks && navigator.locks.request) {
            refreshInProgress = navigator.locks.request('gosri_auth_refresh_lock', async () => {
                return await executeRefresh();
            });
        } else {
            refreshInProgress = executeRefresh();
        }

        return refreshInProgress;
    }

    // Check on login page if already logged in via valid refresh token
    async function checkLoginPageRedirect() {
        const path = window.location.pathname.toLowerCase();
        if (path === '/riderloginpage.html' || path === '/captainloginpage.html' || path === '/ridersign-in.html' || path === '/captainsign-in.html') {
            // Agar refresh_token cookie hai, toh try silent refresh
            if (getCookie("refresh_token")) {
                const refreshed = await doRefreshToken();
                if (refreshed) {
                    if (path.includes('captain')) {
                        window.location.href = HOME_CAPTAIN;
                    } else {
                        window.location.href = HOME_RIDER;
                    }
                }
            }
        }
    }

    // Proactive silent refresh (30 seconds before access token expires)
    async function checkTokenExpiry() {
        const path = window.location.pathname.toLowerCase();
        if (path.includes('login') || path.includes('sign-in') || path.includes('signin')) {
            return;
        }

        const expiry = getCookie("jwt_expiry");
        if (expiry) {
            const expiryTime = parseInt(expiry, 10);
            const remainingMs = expiryTime - Date.now();

            // Expire hone se 30 second pehle refresh karo
            if (remainingMs <= 30000) {
                const refreshed = await doRefreshToken();
                if (!refreshed && remainingMs <= 0) {
                    console.warn("Session expired and refresh failed. Redirecting to login...");
                    handleRedirect();
                }
            }
        }
    }

    checkLoginPageRedirect();
    checkTokenExpiry();
    setInterval(checkTokenExpiry, 15000);

    // Save original fetch
    const originalFetch = window.fetch;

    // Intercept window.fetch to capture 401 & retry once after silent refresh
    window.fetch = async function(...args) {
        const [resource, config] = args;
        const url = typeof resource === 'string' ? resource : (resource && resource.url ? resource.url : '');

        // Do not intercept auth refresh/logout or login endpoints to prevent infinite loops
        if (url.includes('/auth/refresh') || url.includes('/auth/logout') || url.includes('/riderLogin') || url.includes('/login/captain')) {
            return originalFetch(...args);
        }

        // Pre-check silent refresh before sending request
        await checkTokenExpiry();

        try {
            let response = await originalFetch(...args);

            // Agar 401 aaya, ek baar token refresh karke retry karo
            if (response.status === 401) {
                console.warn(`Got 401 for ${url}. Attempting token refresh...`);
                const refreshed = await doRefreshToken();
                if (refreshed) {
                    console.log(`Token refreshed successfully. Retrying request: ${url}`);
                    response = await originalFetch(...args);
                } else {
                    console.warn(`Token refresh failed after 401. Redirecting to login...`);
                    handleRedirect();
                }
            }
            return response;
        } catch (error) {
            throw error;
        }
    };
})();
