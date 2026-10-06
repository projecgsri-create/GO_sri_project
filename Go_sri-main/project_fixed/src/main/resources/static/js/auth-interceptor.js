// Global Auth Interceptor and Idle Session Expiry Checker
(function() {
    // Utility to read cookies
    function getCookie(name) {
        let nameEQ = name + "=";
        let ca = document.cookie.split(';');
        for (let i = 0; i < ca.length; i++) {
            let c = ca[i];
            while (c.charAt(0) == ' ') c = c.substring(1, c.length);
            if (c.indexOf(nameEQ) == 0) return c.substring(nameEQ.length, c.length);
        }
        return null;
    }

    // Function to handle redirection on session expiration
    function handleRedirect() {
        const path = window.location.pathname.toLowerCase();
        // If we are already on a login page, do not redirect
        if (path.includes('login')) {
            return;
        }

        const searchParams = new URLSearchParams(window.location.search);
        const source = searchParams.get('source');

        // Check if page or source is captain-related
        if (path.includes('captain') || path.includes('dashboard') || source === 'captain') {
            window.location.href = '/CaptainLoginpage.html?error=sessionExpired';
        } else if (path.includes('rider') || path.includes('homepage') || path.includes('booking') || path.includes('tracking') || source === 'rider') {
            window.location.href = '/RiderLoginpage.html?error=sessionExpired';
        } else {
            // Fallback based on stored role emails
            if (sessionStorage.getItem('captainEmail') && !sessionStorage.getItem('riderEmail')) {
                window.location.href = '/CaptainLoginpage.html?error=sessionExpired';
            } else {
                window.location.href = '/RiderLoginpage.html?error=sessionExpired';
            }
        }
    }

    // Function to check if the token is expired
    function checkTokenExpiry() {
        const path = window.location.pathname.toLowerCase();
        // If we are already on a login page, do not check or redirect
        if (path.includes('login')) {
            return;
        }

        const expiry = getCookie("jwt_expiry");
        if (expiry) {
            const expiryTime = parseInt(expiry, 10);
            // If expired or expiring within 5 seconds, trigger redirect
            if (Date.now() > expiryTime - 5000) {
                console.warn("Session token expired or is about to expire. Redirecting to login...");
                handleRedirect();
            }
        }
    }

    // Check on script load
    checkTokenExpiry();

    // Check periodically every 15 seconds while user is active or idle on the page
    setInterval(checkTokenExpiry, 15000);

    // Save original fetch
    const originalFetch = window.fetch;

    // Intercept window.fetch to capture 401 & 403 API responses
    window.fetch = async function(...args) {
        // Run pre-check
        checkTokenExpiry();
        
        try {
            const response = await originalFetch(...args);
            if (response.status === 401) {
                console.warn(`API call returned 401. Redirecting to login...`);
                handleRedirect();
            }
            // 403 ko ignore karo kyunki woh authorized-endpoint na hone ki wajah se aa sakta hai
            return response;
        } catch (error) {
            throw error;
        }
    };
})();
