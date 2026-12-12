import { Fragment, useEffect, useRef, useState } from "react";
import "./LandingPage.css";

type LandingPageProps = {
  theme: "light" | "dark";
  onToggleTheme: () => void;
  onSignIn: () => void;
};

const benefits = [
  {
    number: "01",
    title: "Incident Management",
    description:
      "Capture and track incidents, manage priority and status, assign ownership, and follow the activity timeline.",
  },
  {
    number: "02",
    title: "SLA Intelligence",
    description:
      "See response and resolution deadlines, monitor compliance, and follow escalation visibility.",
  },
  {
    number: "03",
    title: "AI Resolution Copilot",
    description:
      "Review AI-assisted diagnosis, root cause suggestions, and investigation guidance before acting.",
  },
  {
    number: "04",
    title: "Knowledge Intelligence",
    description:
      "Ingest operational documents, search them semantically, and get grounded answers with sources.",
  },
];

const steps = [
  {
    number: "01",
    title: "Report",
    description: "Capture and classify incidents with the context responders need.",
  },
  {
    number: "02",
    title: "Investigate",
    description: "Use operational context and AI-assisted diagnosis to explore the issue.",
  },
  {
    number: "03",
    title: "Respond",
    description: "Coordinate team ownership and track SLA commitments as work progresses.",
  },
  {
    number: "04",
    title: "Resolve",
    description: "Use grounded recommendations and record the outcome for your team.",
  },
];

const questions = [
  {
    question: "What can I track in the incident workspace?",
    answer:
      "Incidents include service, severity, priority, status, assignment, activity, comments, and SLA state.",
  },
  {
    question: "Can OpsPilot change an incident automatically?",
    answer:
      "No. AI diagnosis and resolution responses are recommendations. An operator decides whether to take action.",
  },
  {
    question: "Can the assistant use our operational documents?",
    answer:
      "The knowledge assistant can answer questions using documents uploaded to the workspace. PDF and TXT files are supported.",
  },
  {
    question: "Who can upload or remove knowledge documents?",
    answer:
      "Managers and admins can upload documents. Document deletion is restricted to admins.",
  },
  {
    question: "Who can assign an incident?",
    answer:
      "Managers and admins can assign incidents to team members. Other authenticated users can review incident details and history.",
  },
  {
    question: "What role does a new account receive?",
    answer:
      "New registrations receive the Engineer role. An administrator can manage account roles in the workspace.",
  },
];

function RevealSection({
  children,
  className = "",
  id,
}: {
  children: React.ReactNode;
  className?: string;
  id?: string;
}) {
  const sectionRef = useRef<HTMLElement | null>(null);
  const [visible, setVisible] = useState(false);

  useEffect(() => {
    const section = sectionRef.current;
    if (!section) return;
    if (!("IntersectionObserver" in window)) {
      setVisible(true);
      return;
    }

    const observer = new IntersectionObserver(
      ([entry]) => {
        if (entry.isIntersecting) {
          setVisible(true);
          observer.disconnect();
        }
      },
      { threshold: 0.12 },
    );
    observer.observe(section);
    return () => observer.disconnect();
  }, []);

  return (
    <section
      ref={sectionRef}
      id={id}
      className={`landing-reveal ${visible ? "is-visible" : ""} ${className}`}
    >
      {children}
    </section>
  );
}

function TaglineReveal() {
  const wordRefs = useRef<(HTMLSpanElement | null)[]>([]);
  const words = [
    "Less",
    "time",
    "reconstructing",
    "the",
    "incident.",
    "More",
    "time",
    "restoring",
    "the",
    "service.",
  ];

  useEffect(() => {
    if (!("IntersectionObserver" in window)) {
      wordRefs.current.forEach((word) => word?.classList.add("word-visible"));
      return;
    }

    const observer = new IntersectionObserver(
      (entries) => {
        entries.forEach((entry) => {
          if (!entry.isIntersecting) return;
          entry.target.classList.add("word-visible");
          observer.unobserve(entry.target);
        });
      },
      { threshold: 0.7, rootMargin: "0px 0px -8% 0px" },
    );
    wordRefs.current.forEach((word) => word && observer.observe(word));
    return () => observer.disconnect();
  }, []);

  return (
    <h2 className="landing-tagline heading-3">
      {words.map((word, index) => (
        <Fragment key={`${word}-${index}`}>
          {index === 5 && <br className="tagline-break" />}
          <span
            ref={(element) => {
              wordRefs.current[index] = element;
            }}
            className="tagline-word"
          >
            {word}
          </span>
          {index !== 4 && index !== words.length - 1 ? " " : null}
        </Fragment>
      ))}
    </h2>
  );
}

function ProductPreview({ onSignIn }: { onSignIn: () => void }) {
  return (
    <div className="landing-preview" aria-label="OpsPilot workspace preview">
      <div className="preview-window-bar">
        <div className="preview-window-dots" aria-hidden="true">
          <span />
          <span />
          <span />
        </div>
        <span>OPSPILOT WORKSPACE</span>
        <span className="preview-window-state">STATIC PRODUCT PREVIEW</span>
      </div>
      <div className="preview-workspace">
        <aside className="preview-sidebar" aria-label="Workspace sections">
          <span className="preview-mark">O</span>
          <span className="preview-nav-item active"><span className="preview-nav-icon" /> Overview</span>
          <span className="preview-nav-item"><span className="preview-nav-icon" /> Incident queue</span>
          <span className="preview-nav-item"><span className="preview-nav-icon" /> Knowledge</span>
          <span className="preview-nav-item"><span className="preview-nav-icon" /> Activity</span>
        </aside>
        <div className="preview-content">
          <div className="preview-content-heading">
            <div>
              <span className="preview-eyebrow">SERVICE OPERATIONS</span>
              <h3>Incident workspace</h3>
            </div>
            <span className="preview-status">Workspace preview</span>
          </div>
          <div className="preview-metric-labels" aria-label="Workspace capabilities">
            <span>Incident queue</span>
            <span>SLA health</span>
            <span>Team workload</span>
          </div>
          <div className="preview-queue">
            <div className="preview-queue-head"><span>RESPONSE WORKFLOW</span><span>PREVIEW</span></div>
            <div className="preview-workflow-row">
              <span className="workflow-node amber" />
              <span><b>Incident intake</b><small>Report service impact</small></span>
              <span className="workflow-connector" />
              <span className="workflow-node teal" />
              <span><b>Team response</b><small>Assign and track progress</small></span>
            </div>
            <div className="preview-workflow-row last">
              <span className="workflow-node coral" />
              <span><b>Service recovery</b><small>Keep actions and context together</small></span>
              <button type="button" onClick={onSignIn}>Open workspace <span aria-hidden="true">↗</span></button>
            </div>
          </div>
          <div className="preview-ai-card">
            <span className="preview-ai-mark" aria-hidden="true">✳</span>
            <span><b>AI RESOLUTION COPILOT</b><small>Knowledge-grounded guidance for investigation</small></span>
            <span className="preview-ai-arrow" aria-hidden="true">↗</span>
          </div>
          <p className="preview-caption">Illustrative interface preview. Sign in to view your workspace.</p>
        </div>
      </div>
    </div>
  );
}

function OperationsScene() {
  return (
    <div className="operations-scene" aria-hidden="true">
      <div className="scene-light scene-light-amber" />
      <div className="scene-light scene-light-teal" />
      <svg className="scene-art" viewBox="0 0 1200 760" preserveAspectRatio="xMidYMid slice">
        <defs>
          <linearGradient id="scene-wall" x1="0" x2="1" y1="0" y2="1">
            <stop offset="0" stopColor="#25222f" />
            <stop offset=".52" stopColor="#11141b" />
            <stop offset="1" stopColor="#1c2028" />
          </linearGradient>
          <linearGradient id="scene-floor" x1="0" x2="0" y1="0" y2="1">
            <stop stopColor="#22212a" stopOpacity=".08" />
            <stop offset="1" stopColor="#06080c" stopOpacity=".96" />
          </linearGradient>
          <linearGradient id="scene-beam" x1="0" x2="1">
            <stop stopColor="#f0ae45" stopOpacity="0" />
            <stop offset=".5" stopColor="#f0ae45" stopOpacity=".22" />
            <stop offset="1" stopColor="#52d6c4" stopOpacity="0" />
          </linearGradient>
          <filter id="scene-blur"><feGaussianBlur stdDeviation="24" /></filter>
          <pattern id="scene-grid" width="64" height="42" patternUnits="userSpaceOnUse" patternTransform="skewX(-28)">
            <path d="M64 0H0V42" fill="none" stroke="#e2ae63" strokeOpacity=".14" strokeWidth="1" />
          </pattern>
          <linearGradient id="rack-face" x1="0" x2="1">
            <stop stopColor="#171821" />
            <stop offset=".48" stopColor="#2b2a37" />
            <stop offset="1" stopColor="#171821" />
          </linearGradient>
        </defs>
        <ellipse cx="610" cy="535" rx="490" ry="170" fill="#d88e35" opacity=".18" filter="url(#scene-blur)" />
        <ellipse cx="860" cy="440" rx="320" ry="150" fill="#1fbda8" opacity=".11" filter="url(#scene-blur)" />
        <path d="M0 0h1200v455L0 610Z" fill="url(#scene-wall)" />
        <path d="M0 510 1200 365v395H0Z" fill="url(#scene-floor)" />
        <path d="M0 520 1200 375v385H0Z" fill="url(#scene-grid)" opacity=".72" />
        <path d="M180 130 870 0l330 120L480 310Z" fill="url(#scene-beam)" opacity=".62" />
        <g opacity=".55" stroke="#87819c" strokeWidth="2">
          <path d="M45 70v400M95 61v395M1120 40v335M1160 62v304" />
          <path d="M0 80 1200 0M0 116 1200 38M0 152 1200 77" opacity=".25" />
        </g>
        <g transform="translate(178 170)">
          {[0, 1, 2, 3].map((rack) => (
            <g key={rack} transform={`translate(${rack * 173} ${rack * -22})`}>
              <path d="M0 0 146 -22v386L0 393Z" fill="url(#rack-face)" stroke="#686375" strokeOpacity=".72" />
              <path d="M12 18 134 0v62L12 81ZM12 96l122-18v62L12 158ZM12 174l122-18v62L12 236ZM12 252l122-18v62L12 314" fill="#101219" stroke="#514d61" strokeOpacity=".8" />
              {[0, 1, 2, 3].map((row) => (
                <g key={row}>
                  <path d={`M24 ${34 + row * 78} 122 ${20 + row * 78}`} stroke="#373847" strokeWidth="3" />
                  <circle cx="31" cy={48 + row * 78} r="3" fill={row === 1 && rack === 2 ? "#51d6c3" : "#e5a443"} />
                  <circle cx="43" cy={46 + row * 78} r="2" fill="#e7b666" opacity=".85" />
                </g>
              ))}
            </g>
          ))}
        </g>
        <g fill="none" strokeLinecap="round">
          <path d="M130 570c195-74 222-13 374-89s220-156 360-113 169-30 298-98" stroke="#f3b85c" strokeOpacity=".82" strokeWidth="2" />
          <path d="M72 624c178-66 306 0 442-70s187-102 298-68 198-6 332-88" stroke="#52d6c4" strokeOpacity=".64" strokeWidth="1.5" />
          <path d="M264 668c141-37 218-111 365-111s209 76 378 8" stroke="#edaa68" strokeOpacity=".6" strokeWidth="1.5" />
        </g>
        <g>
          <circle cx="502" cy="481" r="5" fill="#ffd183" /><circle cx="502" cy="481" r="15" fill="#eba747" opacity=".18" />
          <circle cx="864" cy="368" r="5" fill="#64e2d0" /><circle cx="864" cy="368" r="15" fill="#64e2d0" opacity=".16" />
          <circle cx="1064" cy="270" r="4" fill="#f0bc74" /><circle cx="1064" cy="270" r="13" fill="#f0bc74" opacity=".15" />
        </g>
      </svg>
      <div className="scene-vignette" />
      <div className="scene-status-float"><span className="scene-status-dot" /> INCIDENT RESPONSE <i /> OPERATIONAL CONTEXT</div>
    </div>
  );
}

export default function LandingPage({
  theme,
  onToggleTheme,
  onSignIn,
}: LandingPageProps) {
  const [menuOpen, setMenuOpen] = useState(false);
  const closeMenu = () => setMenuOpen(false);

  useEffect(() => {
    if (!menuOpen) return;
    const handleKeyDown = (event: KeyboardEvent) => {
      if (event.key === "Escape") closeMenu();
    };
    document.body.style.overflow = "hidden";
    window.addEventListener("keydown", handleKeyDown);
    return () => {
      document.body.style.overflow = "";
      window.removeEventListener("keydown", handleKeyDown);
    };
  }, [menuOpen]);

  return (
    <div className="landing-page">
      <a className="landing-skip-link" href="#landing-main">Skip to content</a>
      <header className="landing-header">
        <a className="landing-brand" href="#top" onClick={closeMenu} aria-label="OpsPilot home">
          <span className="landing-brand-mark" aria-hidden="true">O</span>
          <span><strong>OpsPilot</strong><small>IT OPERATIONS</small></span>
        </a>
        <button
          className={`landing-menu-toggle ${menuOpen ? "open" : ""}`}
          type="button"
          aria-label={menuOpen ? "Close navigation menu" : "Open navigation menu"}
          aria-expanded={menuOpen}
          onClick={() => setMenuOpen((open) => !open)}
        >
          <span />
          <span />
        </button>
        <nav className={`landing-nav ${menuOpen ? "menu-open" : ""}`} aria-label="Main navigation">
          <a href="#capabilities" onClick={closeMenu}>Capabilities</a>
          <a href="#workflow" onClick={closeMenu}>How it works</a>
          <a href="#questions" onClick={closeMenu}>Questions</a>
          <button className="landing-theme-toggle" type="button" onClick={onToggleTheme}>
            {theme === "light" ? "Dark theme" : "Light theme"}
          </button>
          <button className="landing-nav-cta button-sm" type="button" onClick={onSignIn}>Sign in</button>
        </nav>
      </header>

      <main id="landing-main">
        <section className="landing-hero" id="top">
          <OperationsScene />
          <div className="landing-hero-copy">
            <span className="landing-kicker"><span /> INTELLIGENT IT OPERATIONS</span>
            <h1 className="heading-1">Resolve incidents.<br /><em>Restore confidence.</em></h1>
            <p className="body-3 landing-hero-subtitle">
              Bring incident management, SLA intelligence, team collaboration, and knowledge-grounded AI together in one operational workspace.
            </p>
            <div className="landing-hero-actions">
              <button className="landing-primary-cta button-md" type="button" onClick={onSignIn}>
                Enter OpsPilot Workspace <span aria-hidden="true">↗</span>
              </button>
              <a className="landing-secondary-cta button-md" href="#capabilities">Explore capabilities <span aria-hidden="true">↓</span></a>
            </div>
            <p className="landing-proof-line">Incident intelligence <span /> SLA visibility <span /> AI-assisted resolution</p>
          </div>
          <div className="landing-hero-preview"><ProductPreview onSignIn={onSignIn} /></div>
        </section>

        <RevealSection className="landing-capabilities" id="capabilities">
          <div className="landing-section-intro">
            <span className="landing-kicker">ONE OPERATIONAL VIEW</span>
            <h2 className="heading-5">Everything your operations team needs.</h2>
            <p className="body-6">Bring response, service commitments, collaboration, and grounded guidance into one operational view.</p>
          </div>
          <div className="benefit-list">
            {benefits.map((benefit) => (
              <article className="benefit-item" key={benefit.number}>
                <span className="benefit-number">{benefit.number}</span>
                <div><h3 className="title-3">{benefit.title}</h3><p className="body-6">{benefit.description}</p></div>
                <span className="benefit-arrow" aria-hidden="true">↗</span>
              </article>
            ))}
          </div>
        </RevealSection>

        <RevealSection className="landing-tagline-section">
          <span className="landing-kicker">THE OPSPILOT APPROACH</span>
          <TaglineReveal />
          <p className="body-6">Keep operational context close to the people restoring service.</p>
        </RevealSection>

        <RevealSection className="landing-workflow" id="workflow">
          <div className="landing-section-intro">
            <span className="landing-kicker">A CLEARER RESPONSE</span>
            <h2 className="heading-5">From incident report to informed action.</h2>
          </div>
          <div className="workflow-steps">
            {steps.map((step) => (
              <article className="workflow-step" key={step.number}>
                <span className="workflow-step-number">{step.number}</span>
                <h3 className="title-2">{step.title}</h3>
                <p className="body-6">{step.description}</p>
              </article>
            ))}
          </div>
        </RevealSection>

        <RevealSection className="landing-proof-section">
          <div className="proof-copy">
            <span className="landing-kicker">BUILT AROUND REAL RESPONSE WORK</span>
            <h2 className="heading-5">The details stay attached to the work.</h2>
            <p className="body-6">Incident status, comments, assignment, and activity history live together. The knowledge assistant adds guidance from documents your team uploads.</p>
          </div>
          <div className="proof-capabilities">
            <span><b>01</b> Incident lifecycle</span>
            <span><b>02</b> SLA health</span>
            <span><b>03</b> Team assignment</span>
            <span><b>04</b> Knowledge grounded guidance</span>
          </div>
        </RevealSection>

        <RevealSection className="landing-faq" id="questions">
          <div className="landing-section-intro">
            <span className="landing-kicker">PRODUCT DETAILS</span>
            <h2 className="heading-5">Questions, answered.</h2>
          </div>
          <div className="faq-list">
            {questions.map((item) => (
              <details key={item.question}>
                <summary className="title-3">{item.question}<span aria-hidden="true">＋</span></summary>
                <p className="body-6">{item.answer}</p>
              </details>
            ))}
          </div>
        </RevealSection>

        <RevealSection className="landing-final-cta">
          <div>
            <span className="landing-kicker">KEEP CONTEXT CLOSE</span>
            <h2 className="heading-5">Bring clarity to every incident.</h2>
            <p className="body-6">Give your IT operations team one place to investigate, collaborate, and resolve service issues.</p>
          </div>
          <button className="landing-primary-cta button-md" type="button" onClick={onSignIn}>
            Open OpsPilot <span aria-hidden="true">↗</span>
          </button>
        </RevealSection>
      </main>

      <footer className="landing-footer">
        <a className="landing-brand footer-brand" href="#top">
          <span className="landing-brand-mark" aria-hidden="true">O</span>
          <span><strong>OpsPilot</strong><small>IT OPERATIONS</small></span>
        </a>
        <p className="caption-5">Operational context for incident response.</p>
        <button type="button" onClick={onSignIn}>Sign in</button>
        <small className="landing-copyright">© 2026 OpsPilot</small>
      </footer>
    </div>
  );
}
