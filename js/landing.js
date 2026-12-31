// (2026-07-13) Add Faiora interactive studio, ember canvas & FAQ logic. Prev: none
(function () {
    'use strict';

    // Module definitions for the Interactive 3D Hardware Studio (01 to 05)
    const STUDIO_MODULES = {
        '01-dashboard': {
            num: '01',
            route: '#/',
            title: 'Home Dashboard & Daily Focus',
            description:
                'Command your entire day from a single obsidian-and-ember workspace with live completion rings, pinned priority notebooks, and active streak tracking.',
            bullets: [
                'Real-time daily task completion ring & active focus streak counter',
                'Pinned priority notebooks with inline SVG progress & milestone bars',
                'Instant quick-capture modals and integrated Pomodoro focus timer'
            ],
            screens: {
                desktop: 'assets/landing/screenshots/01-dashboard-desktop.png',
                tablet: 'assets/landing/screenshots/01-dashboard-tablet.png',
                mobile: 'assets/landing/screenshots/01-dashboard-mobile.png'
            }
        },
        '02-notes': {
            num: '02',
            route: '#/notes',
            title: 'Rich Notes & Categorized Notebooks',
            description:
                'Craft structured documents with custom section tabs, color-coded glass themes, interactive SVG line/bar/donut charts, PIN locks, and 1-click cloud sharing.',
            bullets: [
                'Custom section tabs (Business, Family, Fitness) & multi-label filtering',
                'Rich formatting toolbar with interactive charts, checklists & version history',
                'Instant public read-only links powered by share_note.html'
            ],
            screens: {
                desktop: 'assets/landing/screenshots/02-notes-desktop.png',
                tablet: 'assets/landing/screenshots/02-notes-tablet.png',
                mobile: 'assets/landing/screenshots/02-notes-mobile.png'
            }
        },
        '03-tasks': {
            num: '03',
            route: '#/quick-tasks',
            title: 'Quick Tasks & Notepad View',
            description:
                'Capture action items at the speed of thought using real-time speech-to-text microphone input, batch deadline modifiers, and fiery completion physics.',
            bullets: [
                'Animated speech-to-text microphone wave input for hands-free capture',
                'Multi-select batch deadline shifter (+1 Day, Tomorrow, Next Week)',
                'Signature fire spark burst & ember disintegrate completion physics'
            ],
            screens: {
                desktop: 'assets/landing/screenshots/03-tasks-desktop.png',
                tablet: 'assets/landing/screenshots/03-tasks-tablet.png',
                mobile: 'assets/landing/screenshots/03-tasks-mobile.png'
            }
        },
        '04-alarms': {
            num: '04',
            route: '#/alarms',
            title: 'Smart Alarms & Native Wheel Picker',
            description:
                'Never miss a critical block with tactile scroll-wheel time pickers, custom day-of-week repeat circles, and native Android lock-screen ringing.',
            bullets: [
                'Custom M-T-W-T-F-S-S day circles with configurable snooze intervals',
                'Native Android lock-screen full-screen swipe-to-dismiss alarm overlay',
                'Built-in custom alarm_ringtone.mp3 audio engine & pull-down actions'
            ],
            screens: {
                desktop: 'assets/landing/screenshots/04-alarms-desktop.png',
                tablet: 'assets/landing/screenshots/04-alarms-tablet.png',
                mobile: 'assets/landing/screenshots/04-alarms-mobile.png'
            }
        },
        '05-calendar': {
            num: '05',
            route: '#/calendar',
            title: 'Interactive Calendar & 3-Way Cloud Sync',
            description:
                'Visualize every deadline across your month with color-coded task indicators, backed by Faiora’s offline-first 3-way Firestore merge engine.',
            bullets: [
                'Interactive monthly deadline grid with instant date-prefilled task creation',
                'Offline-first 3-way Firestore sync with automatic conflict resolution',
                'Automated daily cloud snapshots & JSON restore via backup.html'
            ],
            screens: {
                desktop: 'assets/landing/screenshots/05-calendar-desktop.png',
                tablet: 'assets/landing/screenshots/05-calendar-tablet.png',
                mobile: 'assets/landing/screenshots/05-calendar-mobile.png'
            }
        }
    };

    // Spawn authentic Faiora click sparks
    function spawnFireSparks(x, y, count = 14) {
        for (let i = 0; i < count; i++) {
            const spark = document.createElement('div');
            spark.className = 'faiora-spark';
            const angle = Math.random() * Math.PI * 2;
            const distance = 24 + Math.random() * 68;
            const tx = Math.cos(angle) * distance;
            const ty = Math.sin(angle) * distance - 18;
            spark.style.left = `${x}px`;
            spark.style.top = `${y}px`;
            spark.style.setProperty('--tx', `${tx}px`);
            spark.style.setProperty('--ty', `${ty}px`);
            if (Math.random() > 0.45) {
                spark.style.background = '#fbbf24';
            }
            document.body.appendChild(spark);
            setTimeout(() => spark.remove(), 760);
        }
    }

    // Trigger authentic Faiora spritesheet fire wipe overlay
    function triggerFireWipeTransition(callback) {
        const overlay = document.getElementById('faiora-fire-wipe-overlay');
        if (!overlay) {
            if (callback) callback();
            return;
        }
        overlay.classList.remove('is-sweeping');
        void overlay.offsetWidth;
        overlay.classList.add('is-sweeping');

        setTimeout(() => {
            if (callback) callback();
        }, 420);

        setTimeout(() => {
            overlay.classList.remove('is-sweeping');
        }, 1260);
    }

    // Initialize Interactive 3D Hardware Studio
    function initHardwareStudio() {
        const moduleBtns = document.querySelectorAll('.studio-module-btn');
        const viewportBtns = document.querySelectorAll('.viewport-filter-pill');
        const studioCanvas = document.getElementById('studio-3d-canvas');

        const imgDesktop = document.getElementById('studio-screen-desktop');
        const imgTablet = document.getElementById('studio-screen-tablet');
        const imgMobile = document.getElementById('studio-screen-mobile');

        const descKicker = document.getElementById('studio-desc-kicker');
        const descRoute = document.getElementById('studio-desc-route');
        const descTitle = document.getElementById('studio-desc-title');
        const descCopy = document.getElementById('studio-desc-copy');
        const descBullets = document.getElementById('studio-desc-bullets');

        moduleBtns.forEach((btn) => {
            btn.addEventListener('click', (e) => {
                const modKey = btn.getAttribute('data-module');
                const modData = STUDIO_MODULES[modKey];
                if (!modData) return;

                moduleBtns.forEach((b) => b.classList.remove('active'));
                btn.classList.add('active');

                const rect = btn.getBoundingClientRect();
                spawnFireSparks(e.clientX || rect.left + rect.width / 2, e.clientY || rect.top + rect.height / 2, 12);

                // Smooth crossfade on 3D device screens
                [imgDesktop, imgTablet, imgMobile].forEach((img) => {
                    if (img) img.style.opacity = '0.25';
                });

                setTimeout(() => {
                    if (imgDesktop) imgDesktop.src = modData.screens.desktop;
                    if (imgTablet) imgTablet.src = modData.screens.tablet;
                    if (imgMobile) imgMobile.src = modData.screens.mobile;

                    if (descKicker) descKicker.textContent = `MODULE ${modData.num}`;
                    if (descRoute) descRoute.textContent = modData.route;
                    if (descTitle) descTitle.textContent = modData.title;
                    if (descCopy) descCopy.textContent = modData.description;
                    if (descBullets) {
                        descBullets.innerHTML = modData.bullets
                            .map((item) => `<li>${item}</li>`)
                            .join('');
                    }

                    [imgDesktop, imgTablet, imgMobile].forEach((img) => {
                        if (img) img.style.opacity = '1';
                    });
                }, 150);
            });
        });

        viewportBtns.forEach((pill) => {
            pill.addEventListener('click', (e) => {
                const mode = pill.getAttribute('data-viewport-filter');
                viewportBtns.forEach((p) => p.classList.remove('active'));
                pill.classList.add('active');
                if (studioCanvas && mode) {
                    studioCanvas.setAttribute('data-viewport-mode', mode);
                }
                spawnFireSparks(e.clientX || window.innerWidth / 2, e.clientY || 300, 10);
            });
        });
    }

    // Initialize FAQ Accordion
    function initFaqAccordion() {
        const items = document.querySelectorAll('.faq-accordion-item');
        items.forEach((item) => {
            const trigger = item.querySelector('.faq-question-trigger');
            const panel = item.querySelector('.faq-answer-panel');
            if (!trigger || !panel) return;

            if (item.classList.contains('is-open')) {
                panel.style.maxHeight = panel.scrollHeight + 'px';
            }

            trigger.addEventListener('click', () => {
                const isOpen = item.classList.contains('is-open');
                items.forEach((other) => {
                    other.classList.remove('is-open');
                    const otherPanel = other.querySelector('.faq-answer-panel');
                    if (otherPanel) otherPanel.style.maxHeight = '0px';
                });

                if (!isOpen) {
                    item.classList.add('is-open');
                    panel.style.maxHeight = panel.scrollHeight + 'px';
                }
            });
        });
    }

    // Initialize Ambient Fire Video & Rising Ember Particle Canvas
    function initFireAtmosphere() {
        const videoEl = document.getElementById('faiora-bg-video');
        if (videoEl) {
            const isMobile = window.innerWidth < 768;
            videoEl.src = isMobile ? 'fire_bg_video_hd_mobile.mp4' : 'fire_bg_video_hd_desktop_tablet.mp4';
            videoEl.play().catch(() => {});
        }

        const canvas = document.getElementById('faiora-ember-canvas');
        if (!canvas) return;
        const ctx = canvas.getContext('2d');
        let width = (canvas.width = window.innerWidth);
        let height = (canvas.height = window.innerHeight);

        window.addEventListener('resize', () => {
            width = canvas.width = window.innerWidth;
            height = canvas.height = window.innerHeight;
        });

        const emberCount = 38;
        const embers = Array.from({ length: emberCount }, () => ({
            x: Math.random() * width,
            y: Math.random() * height,
            r: 1 + Math.random() * 2.2,
            vx: (Math.random() - 0.5) * 0.45,
            vy: -0.35 - Math.random() * 0.85,
            alpha: 0.2 + Math.random() * 0.55,
            color: Math.random() > 0.35 ? '#f97316' : '#fbbf24'
        }));

        function drawEmbers() {
            ctx.clearRect(0, 0, width, height);
            for (const p of embers) {
                p.x += p.vx;
                p.y += p.vy;
                if (p.y < -10) {
                    p.y = height + 10;
                    p.x = Math.random() * width;
                }
                if (p.x < -10) p.x = width + 10;
                if (p.x > width + 10) p.x = -10;

                ctx.save();
                ctx.globalAlpha = p.alpha;
                ctx.fillStyle = p.color;
                ctx.shadowColor = p.color;
                ctx.shadowBlur = 8;
                ctx.beginPath();
                ctx.arc(p.x, p.y, p.r, 0, Math.PI * 2);
                ctx.fill();
                ctx.restore();
            }
            requestAnimationFrame(drawEmbers);
        }
        requestAnimationFrame(drawEmbers);
    }

    // Wire up interactive Fire Wipe & Spark Demo buttons
    function initFireDemoTriggers() {
        const wipeTriggerBtn = document.getElementById('btn-trigger-fire-wipe');
        if (wipeTriggerBtn) {
            wipeTriggerBtn.addEventListener('click', (e) => {
                spawnFireSparks(e.clientX, e.clientY, 22);
                triggerFireWipeTransition();
            });
        }
    }

    // Smooth Scrollspy for Top Pill Nav
    function initNavScrollSpy() {
        const navLinks = document.querySelectorAll('.navbar-pill-link');
        const sections = Array.from(navLinks)
            .map((link) => {
                const id = link.getAttribute('href')?.replace('#', '');
                return id ? document.getElementById(id) : null;
            })
            .filter(Boolean);

        window.addEventListener(
            'scroll',
            () => {
                const scrollPos = window.scrollY + 140;
                let currentId = '';
                for (const sec of sections) {
                    if (sec.offsetTop <= scrollPos) {
                        currentId = sec.id;
                    }
                }
                navLinks.forEach((link) => {
                    const href = link.getAttribute('href');
                    link.classList.toggle('active', href === `#${currentId}`);
                });
            },
            { passive: true }
        );
    }

    document.addEventListener('DOMContentLoaded', () => {
        initHardwareStudio();
        initFaqAccordion();
        initFireAtmosphere();
        initFireDemoTriggers();
        initNavScrollSpy();
    });
})();

