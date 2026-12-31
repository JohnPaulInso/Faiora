// ==========================================================================
// FAIORA SERVICE WORKER — FCM Background Push + Local Notifications
// ==========================================================================
/*
 * Faiora Service Worker (sw.js)
 * v1.0.4 - Added Data-only payload support for reliable background notifications
 */
// This service worker handles:
//   1. FCM background push messages (when app is closed)
//   2. Local notification display (when app is open)
//   3. Notification click → open/focus the app
//   4. Notification dismiss action
//
// LABEL: SW-FCM — Firebase Cloud Messaging integration
// LABEL: SW-LOCAL — Local notification scheduling
// LABEL: SW-CLICK — Notification click handling
// ==========================================================================

// --------------------------------------------------------------------------
// SECTION: SW-FCM — Import Firebase Messaging for background push
// --------------------------------------------------------------------------
// (2026-07-13) Use local vendor scripts for offline support. Prev: gstatic remote
importScripts('assets/vendor/firebase-app-compat.js');
importScripts('assets/vendor/firebase-messaging-compat.js');

// Initialize Firebase in the service worker
// NOTE: This must match the config in index.html
firebase.initializeApp({
    apiKey: "AIzaSyDktbyVgI7AAwaY2u-KsWBRwLZawy0949s",
    authDomain: "faiora-24f4a.firebaseapp.com",
    projectId: "faiora-24f4a",
    storageBucket: "faiora-24f4a.firebasestorage.app",
    messagingSenderId: "752265363994",
    appId: "1:752265363994:web:78795bfad67d2d541e07a3",
    measurementId: "G-B0DWSL1JMV"
});

// Get Firebase Messaging instance for background message handling
const messaging = firebase.messaging();

// --------------------------------------------------------------------------
// SECTION: SW-FCM — Handle background push messages from Cloud Functions
// --------------------------------------------------------------------------
// This fires when a push message arrives and the app is NOT in the foreground.
// The notification is automatically shown by Firebase SDK if a 'notification'
// payload is present. This handler is for data-only messages or custom logic.
// (2026-07-13) Helper to check completed task IDs in SW cache. Prev: none
const COMPLETED_CACHE_NAME = 'faiora-completed-state-v1';
const COMPLETED_CACHE_URL = '/__faiora_completed_ids__';

async function getCompletedTaskIdSet() {
    try {
        const cache = await caches.open(COMPLETED_CACHE_NAME);
        const res = await cache.match(COMPLETED_CACHE_URL);
        if (!res) return new Set();
        const arr = await res.json();
        return new Set(Array.isArray(arr) ? arr.map(String) : []);
    } catch (e) {
        return new Set();
    }
}

async function saveCompletedTaskIds(ids = []) {
    try {
        const cache = await caches.open(COMPLETED_CACHE_NAME);
        const unique = Array.from(new Set((ids || []).map(String)));
        await cache.put(COMPLETED_CACHE_URL, new Response(JSON.stringify(unique), {
            headers: { 'Content-Type': 'application/json' }
        }));
    } catch (e) {}
}

messaging.onBackgroundMessage(async (payload) => {
    console.log('🔥 [SW] Background message received:', payload);

    // Handle Data-only messages from Cloud Functions
    if (payload.data) {
        const title = payload.data.title || '🔥 Faiora Reminder';
        const body = payload.data.body || 'You have a task due!';
        const taskId = payload.data.taskId || Date.now();
        // (2026-07-13) Drop push if task already marked completed. Prev: always shown
        const completedSet = await getCompletedTaskIdSet();
        if (taskId && completedSet.has(String(taskId))) {
            return;
        }

        return self.registration.showNotification(title, {
            body: body,
            icon: 'logo.png',
            badge: 'logo.png',
            // (2026-07-13) Use unified task tag & tomorrow action. Prev: faiora- prefix
            tag: 'faiora-task-' + taskId,
            renotify: true,
            vibrate: [200, 100, 200],
            requireInteraction: true,
            // (2026-07-13) Use 4 quick tap actions with inline Add New. Prev: 3 actions
            actions: [
                { action: 'complete_task', title: '✓ Done' },
                { action: 'snooze_1h', title: '+1hr Later' },
                // (2026-07-13) Rename Tmrw action to Tomorrow. Prev: Tmrw
                { action: 'tomorrow', title: 'Tomorrow' },
                { action: 'add_new', type: 'text', title: 'Add New', placeholder: 'Type a new task (Later)...' }
            ],
            data: {
                url: self.location.origin,
                taskId: taskId
            }
        });
    }
});

// --------------------------------------------------------------------------
// SECTION: SW-LOCAL — Handle local notification messages from main app
// --------------------------------------------------------------------------
// The main app sends messages via postMessage() for client-side scheduling
// (works as a fallback when the app is open)
self.addEventListener('message', (event) => {
    const data = event.data;

    // LABEL: SW-LOCAL-SCHEDULE — Schedule a local notification
    if (data && data.type === 'SCHEDULE_NOTIFICATION') {
        const { title, body, tag, timestamp } = data;
        const delay = timestamp - Date.now();

        if (delay <= 0) {
            showLocalNotification(title, body, tag);
        } else {
            setTimeout(() => {
                showLocalNotification(title, body, tag);
            }, delay);
        }
    }

    // LABEL: SW-LOCAL-CANCEL — Cancel/close a notification
    if (data && data.type === 'CANCEL_NOTIFICATION') {
        self.registration.getNotifications({ tag: data.tag }).then(notifications => {
            notifications.forEach(n => n.close());
        });
    }

    // (2026-07-13) Sync completed task IDs to suppress stale pushes. Prev: none
    if (data && data.type === 'SYNC_COMPLETED_TASKS') {
        saveCompletedTaskIds(data.ids || []);
    }
    if (data && data.type === 'MARK_TASK_COMPLETED' && data.taskId) {
        getCompletedTaskIdSet().then(set => {
            if (data.completed) set.add(String(data.taskId));
            else set.delete(String(data.taskId));
            return saveCompletedTaskIds(Array.from(set));
        });
    }
});

// --------------------------------------------------------------------------
// SECTION: SW-LOCAL — Show a local notification
// --------------------------------------------------------------------------
function showLocalNotification(title, body, tag) {
    self.registration.showNotification(title, {
        body: body,
        icon: 'logo.png',
        badge: 'logo.png',
        tag: tag,
        renotify: true,
        vibrate: [200, 100, 200],
        requireInteraction: true,
        // (2026-07-13) Use 4 quick tap actions in local SW notif. Prev: 2 actions
        actions: [
            { action: 'complete_task', title: '✓ Done' },
            { action: 'snooze_1h', title: '+1hr Later' },
            // (2026-07-13) Rename Tmrw action to Tomorrow. Prev: Tmrw
            { action: 'tomorrow', title: 'Tomorrow' },
            { action: 'add_new', type: 'text', title: 'Add New', placeholder: 'Type a new task (Later)...' }
        ],
        data: {
            url: self.location.origin
        }
    });
}

// --------------------------------------------------------------------------
// SECTION: SW-CLICK — Handle notification tap/click
// --------------------------------------------------------------------------
// When user taps the notification:
//   - "Open App" action or tap body → opens/focuses the app
//   - "Dismiss" action → just closes the notification
self.addEventListener('notificationclick', (event) => {
    event.notification.close();

    // If user clicked "Dismiss", do nothing
    if (event.action === 'dismiss') return;

    // (2026-07-13) Dispatch 4 task actions & inline reply to client. Prev: 3 actions
    if (event.action === 'complete_task' || event.action === 'snooze_1h' || event.action === 'tomorrow' || event.action === 'add_new') {
        event.waitUntil(
            clients.matchAll({ type: 'window', includeUncontrolled: true }).then(clientList => {
                const taskId = event.notification.data?.taskId;
                for (const client of clientList) {
                    client.postMessage({
                        type: 'NOTIFICATION_ACTION',
                        action: event.action,
                        taskId: taskId,
                        text: event.reply || ''
                    });
                }
            })
        );
        return;
    }

    // Otherwise, open or focus the app
    const targetUrl = event.notification.data?.url || self.location.origin;

    event.waitUntil(
        clients.matchAll({ type: 'window', includeUncontrolled: true }).then(clientList => {
            // If the app is already open in a tab, focus it
            for (const client of clientList) {
                if ((client.url.includes('index.html') || client.url.includes('Faiora')) && 'focus' in client) {
                    return client.focus();
                }
            }
            // Otherwise, open a new browser tab/window
            if (clients.openWindow) {
                return clients.openWindow(targetUrl);
            }
        })
    );
});

// --------------------------------------------------------------------------
// SECTION: SW-LIFECYCLE — Install, Activate & Offline Cache
// --------------------------------------------------------------------------
// (2026-07-13) Upgrade to v4 full-asset cache & SWR strategy. Prev: v2 partial
const CACHE_NAME = 'faiora-offline-v4';
const PRECACHE_ASSETS = [
    './',
    './index.html',
    './style.css',
    './manifest.json',
    './logo.png',
    './applogo.png',
    './favicon.png',
    './tailwind.cdn.js',
    'assets/fonts/montserrat-latin.woff2',
    'assets/fonts/montserrat-latin-ext.woff2',
    'assets/fonts/inter-latin.woff2',
    'assets/fonts/newsreader-latin.woff2',
    'assets/fonts/material-symbols-outlined.woff2',
    'assets/nav_icons/home_filled.png',
    'assets/nav_icons/home_outline.png',
    'assets/nav_icons/notes_filled.png',
    'assets/nav_icons/notes_outline.png',
    'assets/nav_icons/quick_tasks_filled.png',
    'assets/nav_icons/quick_tasks_outline.png',
    'assets/nav_icons/alarms_filled.png',
    'assets/nav_icons/alarms_outline.png',
    'assets/nav_icons/calendar_filled.png',
    'assets/nav_icons/calendar_outline.png',
    'assets/vendor/react.production.min.js',
    'assets/vendor/react-dom.production.min.js',
    'assets/vendor/history.production.min.js',
    'assets/vendor/react-router.production.min.js',
    'assets/vendor/react-router-dom.production.min.js',
    'assets/vendor/babel.min.js',
    'assets/vendor/firebase-app-compat.js',
    'assets/vendor/firebase-auth-compat.js',
    'assets/vendor/firebase-firestore-compat.js',
    'assets/vendor/firebase-messaging-compat.js'
];

self.addEventListener('install', (event) => {
    self.skipWaiting();
    event.waitUntil(
        caches.open(CACHE_NAME).then((cache) =>
            Promise.allSettled(PRECACHE_ASSETS.map((asset) => cache.add(asset).catch(() => {})))
        )
    );
});

self.addEventListener('activate', (event) => {
    // (2026-07-13) Purge legacy caches while keeping completed state. Prev: wiped all
    event.waitUntil(
        caches.keys().then((keys) =>
            Promise.all(
                keys
                    .filter((k) => k !== CACHE_NAME && k !== COMPLETED_CACHE_NAME)
                    .map((k) => caches.delete(k))
            )
        ).then(() => self.clients.claim())
    );
});

self.addEventListener('fetch', (event) => {
    if (event.request.method !== 'GET') return;
    const url = new URL(event.request.url);
    if (!url.protocol.startsWith('http')) return;
    if (url.origin.includes('firestore.googleapis.com') || url.origin.includes('identitytoolkit') || url.origin.includes('securetoken.googleapis.com')) return;

    const isLocalDev = url.hostname === '127.0.0.1' || url.hostname === 'localhost';
    const isNavigation = event.request.mode === 'navigate' || url.pathname.endsWith('.html') || url.pathname === '/' || url.pathname.endsWith('/');

    // (2026-07-13) SWR cache-first for fast prod boot, network-first on dev. Prev: always network
    if (isNavigation) {
        if (isLocalDev) {
            event.respondWith(
                fetch(event.request).then((res) => {
                    if (res && res.status === 200) {
                        const clone = res.clone();
                        caches.open(CACHE_NAME).then((cache) => cache.put(event.request, clone));
                    }
                    return res;
                }).catch(() => caches.match(event.request).then((cached) => cached || caches.match('./index.html') || caches.match('./')))
            );
            return;
        }
        event.respondWith(
            caches.match(event.request).then((cached) => {
                const networkFetch = fetch(event.request).then((res) => {
                    if (res && res.status === 200) {
                        const clone = res.clone();
                        caches.open(CACHE_NAME).then((cache) => cache.put(event.request, clone));
                    }
                    return res;
                }).catch(() => cached || caches.match('./index.html') || caches.match('./'));
                return cached || networkFetch;
            })
        );
        return;
    }

    // (2026-07-13) Cache-first with background refresh for static assets. Prev: cache-only
    event.respondWith(
        caches.match(event.request).then((cached) => {
            if (cached) {
                if (!isLocalDev && url.origin === self.location.origin && (url.pathname.endsWith('.js') || url.pathname.endsWith('.css'))) {
                    event.waitUntil(
                        fetch(event.request).then((res) => {
                            if (res && res.status === 200) {
                                return caches.open(CACHE_NAME).then((cache) => cache.put(event.request, res));
                            }
                        }).catch(() => {})
                    );
                }
                return cached;
            }
            return fetch(event.request).then((res) => {
                if (res && res.status === 200 && (url.origin === self.location.origin || url.pathname.endsWith('.js') || url.pathname.endsWith('.woff2'))) {
                    const clone = res.clone();
                    caches.open(CACHE_NAME).then((cache) => cache.put(event.request, clone));
                }
                return res;
            }).catch(() => caches.match('./index.html') || caches.match('./'));
        })
    );
});
