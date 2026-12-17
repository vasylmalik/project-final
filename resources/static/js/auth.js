
function getAuthHeaders(url) {
    const target = new URL(url, window.location.href);

    if (target.origin !== window.location.origin) {
        return {};
    }

    if (!/^\/(api|ui)\//.test(target.pathname)) {
        return {};
    }

    const headers = {};

    const token = document.querySelector('meta[name="jwt-token"]')?.content;
    const csrf = document.querySelector('meta[name="csrf-token"]')?.content;
    const csrfHeader = document.querySelector('meta[name="csrf-header"]')?.content;

    if (token) {
        headers.Authorization = `Bearer ${token}`;
    }

    if (csrf && csrfHeader) {
        headers[csrfHeader] = csrf;
    }

    return headers;
}

// Handle existing jQuery AJAX requests
$.ajaxPrefilter(function (options, originalOptions, jqXHR) {
    Object.entries(getAuthHeaders(options.url))
        .forEach(([name, value]) => {
            jqXHR.setRequestHeader(name, value);
        });
});

// Handle native fetch requests
function authFetch(url, options = {}) {
    const headers = new Headers(options.headers);

    Object.entries(getAuthHeaders(url))
        .forEach(([name, value]) => {
            headers.set(name, value);
        });

    return fetch(url, { ...options, headers });
}

document.addEventListener("submit", async function (event) {
    const form = event.target;

    if (event.defaultPrevented
        || !form.matches("form[data-jwt-form]")) {
        return;
    }

    event.preventDefault();

    const formData = event.submitter
        ? new FormData(form, event.submitter)
        : new FormData(form);

    try {
        const response = await authFetch(form.action, {
            method: "POST",
            body: new URLSearchParams(formData)
        });

        if (response.redirected) {
            window.location.assign(response.url);
            return;
        }

        if (response.status === 401) {
            window.location.assign("/view/login");
            return;
        }

        if (response.headers.get("Content-Type")?.includes("text/html")
            && new URL(response.url).origin === window.location.origin) {

            const html = await response.text();

            history.replaceState(null, "", response.url);
            document.open();
            document.write(html);
            document.close();

        } else if (response.ok) {
            window.location.reload();
        } else {
            alert("Request failed: " + response.status);
        }
    } catch (error) {
        console.error(error);
        alert("Unable to submit the form.");
    }
});
document.addEventListener("click", async event => {
    const link = event.target.closest('a[href^="/api/attachments/download/"]');
    if (!link) return;
    event.preventDefault();
    try {
        const response = await authFetch(link.href);
        if (!response.ok) throw new Error("Download failed (" + response.status + ")");
        const url = URL.createObjectURL(await response.blob());
        const download = document.createElement("a");
        download.href = url;
        download.download = link.closest("th,h6")?.querySelector("a[download]")?.textContent.trim() || "attachment";
        download.click();
        setTimeout(() => URL.revokeObjectURL(url), 60000);
    } catch (error) {
        alert(error.message);
    }
});
