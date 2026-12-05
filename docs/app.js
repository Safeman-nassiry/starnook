// Flip to `true` once StarNook is published on Google Play Console —
// automatically switches all primary CTAs to Google Play with UTM referrer passthrough.
const PLAY_STORE_LIVE = false;
const PLAY_STORE_URL = "https://play.google.com/store/apps/details?id=com.starnook.app";
const DIRECT_APK_URL = "https://github.com/Safeman-nassiry/starnook/releases/latest";

const i18n = {
  en: {
    dir: "ltr",
    lang: "en",
    brandSub: "FIND YOUR LITTLE PLACE",
    navShowcase: "The Experience",
    navPartners: "For Hosts",
    navCities: "Cities",
    navLegal: "Privacy",
    themeLight: "Day Mode",
    themeDark: "Dark Mode",
    kickerLeft: "FOR EVERY TABLE WORTH REMEMBERING",
    kickerRight: "WORLDWIDE · 8 LANGUAGES",
    row1WordA: "TABLES",
    row1WordB: "WORTH",
    row2Word: "SHARING",
    heroManifesto:
      "Whether it's a long-overdue dinner with old friends, a quiet anniversary table for two, or your Sunday morning espresso ritual — StarNook leads you to the places that turn ordinary outings into evenings you'll remember for years, in any city around the world.",
    ctaGetApp: PLAY_STORE_LIVE ? "Get on Google Play" : "Download Free for Android",
    ctaDownload: "See the Experience",
    linkDownload: PLAY_STORE_LIVE ? "Google Play ↗" : "Download for Android ↗",
    stageBadge: "MADE FOR REAL MOMENTS TOGETHER",
    stageTitle: "The Right Table Changes the Whole Evening",
    stageSub:
      "No inflated 5-star hype or noisy ads — only genuine recommendations from people who care about atmosphere, conversation, and a memorable meal.",
    pillar1Title: "Nights Out With Friends",
    pillar1Desc: "Skip the endless 'where should we eat?' debate and land on a table everyone will love.",
    pillar2Title: "Dates & Quiet Celebrations",
    pillar2Desc: "Candlelit dining rooms, warm terraces, and intimate cafés made for anniversaries and evenings for two.",
    pillar3Title: "Your Personal Taste Circle",
    pillar3Desc: "Remember every gem you've loved and share trusted spots whenever friends visit your city or travel abroad.",
    featuredOverline: "HOW IT FEELS",
    featuredTitle: "EVERY OUTING, ELEVATED",
    scrollHint: "Scroll to explore the experience →",
    cursorText: "VIEW",
    screens: [
      {
        tag: "01 · TONIGHT'S TABLE",
        title: "Choose Tonight's Spot Without Second-Guessing",
        desc: "See the neighborhood cafés and restaurants real guests genuinely return to — no sponsored clutter.",
        img: "assets/screens/discover.png",
        alt: "StarNook Discover experience"
      },
      {
        tag: "02 · FEEL THE ATMOSPHERE",
        title: "Know the Mood Before You Walk In",
        desc: "Warm photography, honest community ratings, menus, and atmosphere notes so your evening lands just right.",
        img: "assets/screens/detail.png",
        alt: "StarNook place mood and details"
      },
      {
        tag: "03 · FOR EVERY OCCASION",
        title: "Date Night, Brunch, or Late-Night Catch-Ups",
        desc: "Find cozy corners for two, lively tables for a group of friends, or quiet morning coffee anywhere in the world.",
        img: "assets/screens/search.png",
        alt: "StarNook occasion search"
      },
      {
        tag: "04 · LIKE A LOCAL, EVERYWHERE",
        title: "Discover Hidden Gems Wherever You Travel",
        desc: "Step off the tourist strip and find the beloved neighborhood spots locals save for their closest friends.",
        img: "assets/screens/heatmap.png",
        alt: "StarNook worldwide neighborhood discovery"
      },
      {
        tag: "05 · SHARED MEMORIES",
        title: "Keep & Share the Places That Mean Something",
        desc: "Build personal lists for celebrations, weekend rituals, and dream trips — always ready when someone asks for a recommendation.",
        img: "assets/screens/feed.png",
        alt: "StarNook community stories"
      }
    ],
    citiesTitle: "AROUND THE WORLD",
    partnersTitle: "FOR CAFÉS, RESTAURANTS & CREATORS",
    ledgerRows: [
      { title: "Welcome Guests Who Appreciate Craft ↗", desc: "Connect your café or dining room with people actively looking for atmosphere, hospitality, and real flavor." },
      { title: "Showcase Your Menu, Hours & Vibe ↗", desc: "Switch to a free Professional Account to present your photos, opening hours, and prices beautifully." },
      { title: "Trust Built on Real Experiences ↗", desc: "Let happy guests celebrating birthdays, dates, and reunions become your most authentic ambassadors." },
      { title: "Built for Food & Coffee Creators ↗", desc: "Curate city guides and share your signature taste with explorers in 8 languages worldwide." }
    ],
    marqueeText: "STARNOOK ✦ GOOD COMPANY DESERVES A GREAT TABLE ✦ ",
    footerTitle: "Your next favorite evening is waiting.",
    footerSub: "Join friends, couples, food lovers, and independent cafés sharing honest places worth gathering at — across 8 languages worldwide.",
    btnPrivacy: "Privacy Policy",
    btnDelete: "Delete Account Data",
    btnTop: "Back to Top",
    colophonLeft: "© 2026 StarNook • Find your little place",
    colophonRight: "Made for memorable tables worldwide"
  },
  ar: {
    dir: "rtl",
    lang: "ar",
    brandSub: "اكتشف مكانك المفضّل",
    navShowcase: "التجربة",
    navPartners: "لأصحاب الأماكن",
    navCities: "المدن",
    navLegal: "الخصوصية",
    themeLight: "الوضع النهاري",
    themeDark: "الوضع الليلي",
    kickerLeft: "لكل طاولة تستحق أن تُخلَّد في الذاكرة",
    kickerRight: "حول العالم · 8 لغات",
    row1WordA: "أماكن",
    row1WordB: "تُصنع",
    row2Word: "الذكريات",
    heroManifesto:
      "سواء كانت سهرة طال انتظارها مع الأصدقاء في مطعم دافئ، أو عشاءً رومانسياً يحتفل فيه ثنائي بلحظتهما الخاصة، أو قهوة صباح هادئة في ركن لا يعرفه إلا أهل الحي — StarNook يأخذك إلى الأماكن التي تحوّل كل خروج عادي إلى ذكرى تبقى في البال، في أي مدينة حول العالم.",
    ctaGetApp: PLAY_STORE_LIVE ? "حمّل من Google Play" : "حمّل مجاناً لأندرويد",
    ctaDownload: "اكتشف التجربة",
    linkDownload: PLAY_STORE_LIVE ? "متجر Google Play ↗" : "التحميل لأندرويد ↗",
    stageBadge: "صُمّم للحظات الحقيقية معاً",
    stageTitle: "الطاولة المناسبة تصنع الأمسية بأكملها",
    stageSub:
      "بلا مبالغات وهمية ولا إعلانات مزعجة — فقط توصيات صادقة من أشخاص يهتمون بجمال الأجواء، دفء الحديث، وتجربة تستحق التكرار.",
    pillar1Title: "سهرات الأصدقاء واللّمة الدافئة",
    pillar1Desc: "وداعاً لحيرة «أين نخرج الليلة؟» — اختر في ثوانٍ مكاناً يجمع الكل حول طاولة لا تُنسى.",
    pillar2Title: "المواعيد والاحتفالات الخاصة",
    pillar2Desc: "مطاعم هادئة، جلسات مسائية أنيقة، ومقاهٍ دافئة مثالية للاحتفال بالذكرى والمناسبات الثنائية.",
    pillar3Title: "دائرتك الخاصة للذوق",
    pillar3Desc: "احتفظ بكل مكان أحببته وشارك قوائمك الموثوقة مع أصدقائك كلما سألوك عن أفضل مكان.",
    featuredOverline: "روح التجربة",
    featuredTitle: "كل خروجة لها طابعها الخاص",
    scrollHint: "مرّر لاستكشاف التجربة ←",
    cursorText: "عرض",
    screens: [
      {
        tag: "01 · طاولة الليلة",
        title: "اختر وجهتك الليلة بكل ثقة",
        desc: "تعرّف فوراً على المقاهي والمطاعم التي يعود إليها الناس فعلاً في محيطك دون إعلانات مضلّلة.",
        img: "assets/screens/discover.png",
        alt: "اكتشاف الأماكن في StarNook"
      },
      {
        tag: "02 · عش الأجواء قبل الوصول",
        title: "اعرف روح المكان قبل أن تدخله",
        desc: "صور حقيقية من التجربة، تقييمات منصفة، قوائم طعام، وتفاصيل الأجواء لتضمن أمسية مثالية.",
        img: "assets/screens/detail.png",
        alt: "أجواء وتفاصيل المكان في StarNook"
      },
      {
        tag: "03 · لكل مناسبة مكانها",
        title: "عشاء رومانسي، فطور صباحي، أو سهرة أصدقاء",
        desc: "اعثر على ركن هادئ لشخصين أو طاولة حيوية لمجموعة أصدقاء في أي مدينة حول العالم.",
        img: "assets/screens/search.png",
        alt: "البحث حسب المناسبة في StarNook"
      },
      {
        tag: "04 · كأنك من أهل المدينة",
        title: "اكتشف الجواهر المخفية أينما سافرت",
        desc: "ابتعد عن الأماكن السياحية التقليدية واكتشف الزوايا التي يفضّلها السكان المحليون فعلاً.",
        img: "assets/screens/heatmap.png",
        alt: "استكشاف الأحياء حول العالم في StarNook"
      },
      {
        tag: "05 · ذكريات تُشارك",
        title: "احفظ الأماكن التي صنعت لحظاتك الجميلة",
        desc: "أنشئ قوائم لمناسباتك الخاصة وسهرات نهاية الأسبوع ورحلاتك القادمة وشاركها بلمسة واحدة.",
        img: "assets/screens/feed.png",
        alt: "قصص وتجارب المجتمع في StarNook"
      }
    ],
    citiesTitle: "مدن حول العالم",
    partnersTitle: "لأصحاب المقاهي والمطاعم وصنّاع المحتوى",
    ledgerRows: [
      { title: "استقبل ضيوفاً يقدّرون جودة التجربة ↗", desc: "تواصل مع أشخاص يبحثون فعلاً عن الأجواء الراقية والضيافة الصادقة والنكهة الحقيقية." },
      { title: "اعرض صور محلك وأوقات العمل والأسعار ↗", desc: "حوّل حسابك مجاناً إلى حساب احترافي لعرض معرض صورك وقائمة طعامك وساعات الاستقبال بأناقة." },
      { title: "سمعة تبنيها اللحظات الجميلة ↗", desc: "دع الضيوف الذين يحتفلون بمناسباتهم وأمسياتهم في مكانك يكونون أصدق سفراء لك." },
      { title: "مساحة لصنّاع محتوى القهوة والطعام ↗", desc: "شارك ذائقتك وأدلة مدينتك مع مستكشفين بـ 8 لغات في مختلف أنحاء العالم." }
    ],
    marqueeText: "STARNOOK ✦ الصحبة الجميلة تستحق طاولة رائعة ✦ ",
    footerTitle: "أمسيتك المفضّلة القادمة بانتظارك.",
    footerSub: "انضم إلى الأصدقاء والثنائيات وعشّاق المقاهي والمطاعم المستقلة حول العالم — متاح الآن بـ 8 لغات.",
    btnPrivacy: "سياسة الخصوصية",
    btnDelete: "حذف البيانات",
    btnTop: "العودة للأعلى",
    colophonLeft: "© 2026 StarNook • اكتشف مكانك المفضّل",
    colophonRight: "صُمّم لطاولات وأمسيات لا تُنسى حول العالم"
  },
  fr: {
    dir: "ltr",
    lang: "fr",
    brandSub: "TROUVEZ VOTRE PETIT COIN",
    navShowcase: "L'Expérience",
    navPartners: "Pour les Lieux",
    navCities: "Villes",
    navLegal: "Confidentialité",
    themeLight: "Mode Jour",
    themeDark: "Mode Nuit",
    kickerLeft: "POUR CHAQUE TABLE INOUBLIABLE",
    kickerRight: "DANS LE MONDE · 8 LANGUES",
    row1WordA: "TABLES",
    row1WordB: "À VIVRE",
    row2Word: "ENSEMBLE",
    heroManifesto:
      "Qu'il s'agisse d'un dîner retrouvailles entre amis, d'un tête-à-tête pour célébrer un moment à deux, ou d'un espresso matinal dans un coin secret — StarNook vous guide vers les lieux qui transforment chaque sortie en souvenir durable, partout dans le monde.",
    ctaGetApp: PLAY_STORE_LIVE ? "Télécharger sur Google Play" : "Télécharger pour Android",
    ctaDownload: "Découvrir l'expérience",
    linkDownload: PLAY_STORE_LIVE ? "Google Play ↗" : "Télécharger pour Android ↗",
    stageBadge: "PENSÉ POUR VOS VRAIS MOMENTS",
    stageTitle: "La Bonne Table Change Toute la Soirée",
    stageSub:
      "Sans fausses notes 5 étoiles ni publicités envahissantes — uniquement des adresses sincères recommandées par ceux qui aiment l'atmosphère et les belles rencontres.",
    pillar1Title: "Soirées Entre Amis",
    pillar1Desc: "Fini le débat interminable « on mange où ce soir ? » — trouvez en quelques secondes la table qui met tout le monde d'accord.",
    pillar2Title: "Rendez-vous & Célébrations à Deux",
    pillar2Desc: "Dîners aux chandelles, terrasses chaleureuses et cafés intimes parfaits pour un anniversaire ou une soirée romantique.",
    pillar3Title: "Votre Cercle de Bonnes Adresses",
    pillar3Desc: "Gardez une trace de chaque coup de cœur et partagez vos adresses sûres dès qu'un proche cherche où sortir.",
    featuredOverline: "L'ESPRIT STARNOOK",
    featuredTitle: "CHAQUE SORTIE SUBLIMÉE",
    scrollHint: "Faites défiler pour découvrir l'expérience →",
    cursorText: "VOIR",
    screens: [
      {
        tag: "01 · LA TABLE DE CE SOIR",
        title: "Choisissez Ce Soir Sans Hésiter",
        desc: "Découvrez les cafés et restaurants où les habitués reviennent vraiment, sans bruit sponsorisé.",
        img: "assets/screens/discover.png",
        alt: "Expérience découverte StarNook"
      },
      {
        tag: "02 · RESSENTIR L'AMBIANCE",
        title: "Sentez l'Atmosphère Avant d'Entrer",
        desc: "Photos authentiques, notes sincères, cartes et ambiance pour que votre soirée soit exactement comme vous l'imaginiez.",
        img: "assets/screens/detail.png",
        alt: "Ambiance et fiche lieu StarNook"
      },
      {
        tag: "03 · POUR CHAQUE ENVIE",
        title: "Dîner à Deux, Brunch ou Café Tardif",
        desc: "Trouvez une table intime, un lieu convivial pour un groupe d'amis ou un café calme partout dans le monde.",
        img: "assets/screens/search.png",
        alt: "Recherche par envie StarNook"
      },
      {
        tag: "04 · COMME UN LOCAL PARTOUT",
        title: "Dénichez les Pépites en Voyage",
        desc: "Sortez des sentiers battus et découvrez les adresses de quartier que les locaux se confient entre eux.",
        img: "assets/screens/heatmap.png",
        alt: "Découverte locale mondiale StarNook"
      },
      {
        tag: "05 · SOUVENIRS PARTAGÉS",
        title: "Conservez les Lieux Qui Comptent",
        desc: "Créez vos listes pour vos célébrations, rituels du week-end et prochains voyages.",
        img: "assets/screens/feed.png",
        alt: "Histoires de la communauté StarNook"
      }
    ],
    citiesTitle: "À TRAVERS LE MONDE",
    partnersTitle: "POUR CAFÉS, RESTAURANTS & CRÉATEURS",
    ledgerRows: [
      { title: "Accueillez des Clients Qui Aiment le Savoir-Faire ↗", desc: "Rencontrez des convives qui recherchent l'ambiance, l'accueil sincère et les saveurs mémorables." },
      { title: "Présentez Vos Photos, Horaires et Menus ↗", desc: "Passez gratuitement en Compte Professionnel pour mettre en valeur votre carte et votre atmosphère." },
      { title: "Une Réputation Née de Vrais Moments ↗", desc: "Vos invités qui célèbrent un anniversaire ou une soirée réussie deviennent vos meilleurs ambassadeurs." },
      { title: "Conçu pour les Créateurs Culinaires ↗", desc: "Partagez vos coups de cœur et guides urbains avec une communauté internationale en 8 langues." }
    ],
    marqueeText: "STARNOOK ✦ LES BEAUX MOMENTS MÉRITENT UNE BELLE TABLE ✦ ",
    footerTitle: "Votre prochaine belle soirée vous attend.",
    footerSub: "Rejoignez amis, couples, curieux et cafés indépendants qui partagent des lieux authentiques dans 8 langues à travers le monde.",
    btnPrivacy: "Confidentialité",
    btnDelete: "Supprimer les données",
    btnTop: "Haut de page",
    colophonLeft: "© 2026 StarNook • Trouvez votre petit coin",
    colophonRight: "Conçu pour des tables mémorables dans le monde entier"
  }
};

const globalCities = [
  { ar: "باريس", en: "Paris", tag: "Le Marais · Saint-Germain" },
  { ar: "طوكيو", en: "Tokyo", tag: "Shibuya · Aoyama" },
  { ar: "نيويورك", en: "New York", tag: "West Village · SoHo" },
  { ar: "لندن", en: "London", tag: "Soho · Shoreditch" },
  { ar: "إسطنبول", en: "Istanbul", tag: "Karaköy · Moda" },
  { ar: "لشبونة", en: "Lisbon", tag: "Chiado · Príncipe Real" },
  { ar: "برشلونة", en: "Barcelona", tag: "El Born · Gràcia" },
  { ar: "سيول", en: "Seoul", tag: "Seongsu · Hannam" },
  { ar: "روما", en: "Rome", tag: "Trastevere · Monti" },
  { ar: "دبي", en: "Dubai", tag: "DIFC · Alserkal" },
  { ar: "مراكش", en: "Marrakech", tag: "Guéliz · Medina" },
  { ar: "برلين", en: "Berlin", tag: "Mitte · Kreuzberg" }
];

let activeLang = "en";
let pinTrigger = null;

function renderScreensAndLedger() {
  const t = i18n[activeLang];
  const track = document.getElementById("screensTrack");
  track.innerHTML = t.screens
    .map(
      (s, i) => `
      <article class="sim-card" data-cursor="true">
        <div class="device-shell">
          <img src="${s.img}" alt="${s.alt}" loading="${i < 2 ? "eager" : "lazy"}" />
        </div>
        <div class="sim-card-copy">
          <span class="sim-tag">${s.tag}</span>
          <h3>${s.title}</h3>
          <p>${s.desc}</p>
          <span class="sim-index" dir="ltr">0${i + 1} / 0${t.screens.length}</span>
        </div>
      </article>
    `
    )
    .join("");

  const roster = document.getElementById("citiesRoster");
  roster.innerHTML = globalCities
    .map(
      (c) => `
      <div>
        <span>${activeLang === "ar" ? c.ar : c.en}</span>
        <small>${c.tag}</small>
      </div>
    `
    )
    .join("");

  const ledger = document.getElementById("partnersLedger");
  ledger.innerHTML = t.ledgerRows
    .map(
      (r) => `
      <a class="ledger-row" href="https://github.com/Safeman-nassiry/starnook/releases/latest" target="_blank" rel="noopener" data-cursor="true">
        <div>
          <strong>${r.title}</strong>
          <span>${r.desc}</span>
        </div>
      </a>
    `
    )
    .join("");

  const mq = document.getElementById("marqueeTrack");
  mq.innerHTML = `<span>${t.marqueeText}</span><span>${t.marqueeText}</span><span>${t.marqueeText}</span><span>${t.marqueeText}</span>`;

  bindCursorTargets();
}

function setupScrollAnimations() {
  if (!window.gsap || !window.ScrollTrigger) return;
  window.gsap.registerPlugin(window.ScrollTrigger);

  if (pinTrigger) {
    pinTrigger.kill();
    pinTrigger = null;
  }

  // Only enable subtle kinetic parallax & pinned horizontal scroll on wide desktop viewports
  if (window.innerWidth >= 1024) {
    window.gsap.to("#heroRow1", {
      xPercent: 3,
      ease: "none",
      scrollTrigger: {
        trigger: ".hero-editorial",
        start: "top top",
        end: "bottom top",
        scrub: true
      }
    });

    window.gsap.to("#heroRow2", {
      xPercent: -3,
      ease: "none",
      scrollTrigger: {
        trigger: ".hero-editorial",
        start: "top top",
        end: "bottom top",
        scrub: true
      }
    });
  }

  const section = document.getElementById("showcase");
  const viewport = document.getElementById("screensViewport");
  const track = document.getElementById("screensTrack");

  window.gsap.set(track, { x: 0 });

  const distance = Math.max(0, track.scrollWidth - viewport.clientWidth);
  if (distance <= 40 || window.innerWidth < 1024) return;

  const isRtl = document.documentElement.dir === "rtl";
  const targetX = isRtl ? distance : -distance;

  const tween = window.gsap.to(track, {
    x: targetX,
    ease: "none",
    scrollTrigger: {
      trigger: section,
      pin: true,
      scrub: 1,
      start: "top top+=70",
      end: () => "+=" + distance,
      invalidateOnRefresh: true
    }
  });

  pinTrigger = tween.scrollTrigger;
}

function applyLanguage(lang) {
  activeLang = lang;
  const t = i18n[lang];
  document.documentElement.lang = t.lang;
  document.documentElement.dir = t.dir;

  document.querySelectorAll("[data-i18n]").forEach((el) => {
    const key = el.getAttribute("data-i18n");
    if (t[key]) el.textContent = t[key];
  });

  document.querySelectorAll(".lang-btn").forEach((b) => {
    b.classList.toggle("active", b.dataset.lang === lang);
  });

  const cursorEl = document.getElementById("cursorBadge");
  if (cursorEl) cursorEl.textContent = t.cursorText;

  updateThemeLabel();
  renderScreensAndLedger();

  requestAnimationFrame(() => {
    setupScrollAnimations();
    if (window.ScrollTrigger) window.ScrollTrigger.refresh();
  });
}

function updateThemeLabel() {
  const isNight = document.documentElement.classList.contains("is-night");
  const label = document.getElementById("themeLabel");
  const icon = document.getElementById("themeIcon");
  const t = i18n[activeLang];
  if (label) label.textContent = isNight ? t.themeLight : t.themeDark;
  if (icon) icon.textContent = isNight ? "☀" : "☾";
}

function initTheme() {
  const saved = localStorage.getItem("starnook-theme");
  const isNight = saved ? saved === "night" : true;
  document.documentElement.classList.toggle("is-night", isNight);
  updateThemeLabel();

  document.getElementById("themeToggle")?.addEventListener("click", () => {
    const next = !document.documentElement.classList.contains("is-night");
    document.documentElement.classList.toggle("is-night", next);
    localStorage.setItem("starnook-theme", next ? "night" : "day");
    updateThemeLabel();
  });
}

function initCustomCursor() {
  const badge = document.getElementById("cursorBadge");
  if (!badge || window.matchMedia("(pointer: coarse)").matches) return;

  let mx = -100, my = -100, cx = -100, cy = -100;
  window.addEventListener("mousemove", (e) => {
    mx = e.clientX;
    my = e.clientY;
  });

  function tick() {
    cx += (mx - cx) * 0.18;
    cy += (my - cy) * 0.18;
    badge.style.transform = `translate3d(${cx + 14}px, ${cy - 14}px, 0) scale(${badge.classList.contains("is-visible") ? 1 : 0.5})`;
    requestAnimationFrame(tick);
  }
  tick();
}

function bindCursorTargets() {
  const badge = document.getElementById("cursorBadge");
  if (!badge || window.matchMedia("(pointer: coarse)").matches) return;
  document.querySelectorAll("[data-cursor='true']").forEach((el) => {
    el.addEventListener("mouseenter", () => badge.classList.add("is-visible"));
    el.addEventListener("mouseleave", () => badge.classList.remove("is-visible"));
  });
}

function initMenuOverlay() {
  const overlay = document.getElementById("menuOverlay");
  document.getElementById("menuOpen")?.addEventListener("click", () => {
    overlay?.classList.add("is-open");
    overlay?.setAttribute("aria-hidden", "false");
  });
  const close = () => {
    overlay?.classList.remove("is-open");
    overlay?.setAttribute("aria-hidden", "true");
  };
  document.getElementById("menuClose")?.addEventListener("click", close);
  overlay?.querySelectorAll("a").forEach((a) => a.addEventListener("click", close));
}

function initLenis() {
  if (!window.Lenis || window.innerWidth < 1024) return;
  const lenis = new window.Lenis({ duration: 1.05, smoothWheel: true });
  function raf(time) {
    lenis.raf(time);
    requestAnimationFrame(raf);
  }
  requestAnimationFrame(raf);
}

function applyCampaignAttribution() {
  const params = new URLSearchParams(window.location.search);
  const utmKeys = ["utm_source", "utm_medium", "utm_campaign"];
  const referrerParts = utmKeys
    .map((key) => {
      const val = params.get(key)?.trim();
      return val ? `${key}=${encodeURIComponent(val)}` : null;
    })
    .filter(Boolean);

  let targetUrl = PLAY_STORE_LIVE ? PLAY_STORE_URL : DIRECT_APK_URL;
  if (PLAY_STORE_LIVE && referrerParts.length > 0) {
    const encodedRef = encodeURIComponent(referrerParts.join("&"));
    targetUrl = `${PLAY_STORE_URL}&referrer=${encodedRef}`;
  }
  document.querySelectorAll(".js-primary-download").forEach((link) => {
    link.setAttribute("href", targetUrl);
  });
}

window.addEventListener("DOMContentLoaded", () => {
  initTheme();
  initMenuOverlay();
  initCustomCursor();
  applyCampaignAttribution();

  document.querySelectorAll(".lang-btn").forEach((btn) => {
    btn.addEventListener("click", () => applyLanguage(btn.dataset.lang));
  });

  const urlLang = new URLSearchParams(window.location.search).get("lang")?.toLowerCase();
  applyLanguage(urlLang && i18n[urlLang] ? urlLang : "en");

  setTimeout(() => {
    document.getElementById("preloader")?.classList.add("is-done");
    document.body.classList.add("hero-ready");
    initLenis();
  }, 550);

  let resizeTimer = null;
  window.addEventListener("resize", () => {
    clearTimeout(resizeTimer);
    resizeTimer = setTimeout(() => {
      setupScrollAnimations();
      if (window.ScrollTrigger) window.ScrollTrigger.refresh();
    }, 220);
  });
});
